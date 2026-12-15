package ir.timeir.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import ir.timeir.data.PhotoStore
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.domain.planner.ReminderRule
import ir.timeir.domain.planner.TaskItem
import ir.timeir.notification.ReminderNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Verifies the real AlarmManager calls: which alarms are armed, that stale ones
 * are cancelled on reschedule, and that a fired reminder posts a notification.
 * Robolectric runs at API 28, where exact alarms need no special permission.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class ReminderSchedulerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: PlannerRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var scheduler: ReminderScheduler
    private lateinit var delivery: ReminderDelivery

    private val alarmManager: AlarmManager get() = context.getSystemService(AlarmManager::class.java)
    private val notificationManager: NotificationManager get() = context.getSystemService(NotificationManager::class.java)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(tempFolder.root, "planner.preferences_pb")
        }
        repository = PlannerRepository(
            context,
            PhotoStore(context, File(tempFolder.root, "photos")),
            dataStore = dataStore,
        )
        settingsRepository = SettingsRepository(context)
        runBlocking { settingsRepository.setWorkLogReminderEnabled(true) }
        scheduler = ReminderScheduler(context, repository, settingsRepository)
        delivery = ReminderDelivery(context, repository, settingsRepository)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun reminderAlarms() = shadowOf(alarmManager).scheduledAlarms
        .filter { alarm ->
            val operation = alarm.operation ?: return@filter false
            shadowOf(operation).savedIntent.action == ReminderScheduler.ACTION_REMINDER
        }

    /** The kind carried by an armed reminder alarm. */
    private fun ShadowAlarmManager.ScheduledAlarm.kind(): ReminderKind? {
        val operation = operation ?: return null
        val raw = shadowOf(operation).savedIntent
            .getStringExtra(ReminderScheduler.EXTRA_KIND) ?: return null
        return runCatching { ReminderKind.valueOf(raw) }.getOrNull()
    }

    /** Task and anniversary alarms only; the daily work-log nudge is tested separately. */
    private fun plannerAlarms() = reminderAlarms().filter {
        val kind = it.kind()
        kind == ReminderKind.TASK || kind == ReminderKind.ANNIVERSARY
    }

    private fun midnightAlarm() = shadowOf(alarmManager).scheduledAlarms
        .firstOrNull { alarm ->
            val operation = alarm.operation ?: return@firstOrNull false
            shadowOf(operation).savedIntent.action == ReminderScheduler.ACTION_MIDNIGHT
        }

    private fun futureDateTime(daysAhead: Long, time: LocalTime): Pair<LocalDate, Long> {
        val date = LocalDate.now(ZoneId.systemDefault()).plusDays(daysAhead)
        val trigger = ZonedDateTime.of(date, time, ZoneId.systemDefault()).toInstant().toEpochMilli()
        return date to trigger
    }

    @Test
    fun `future task and anniversary reminders are armed, past and done ones are not`() = runBlocking {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val today = now.toLocalDate()
        val (tomorrow, tomorrowTrigger) = futureDateTime(1, LocalTime.of(10, 30))
        val (_, pastTriggerDate) = futureDateTime(-1, LocalTime.of(9, 0))

        val openId = repository.saveTask(
            TaskItem(date = tomorrow, title = "کار فردا", time = LocalTime.of(10, 30), reminder = true),
        )
        repository.saveTask(TaskItem(date = today.minusDays(1), title = "گذشته", time = LocalTime.of(9, 0), reminder = true))
        repository.saveTask(TaskItem(date = tomorrow, title = "انجامشده", time = LocalTime.of(11, 0), reminder = true, done = true))
        repository.saveTask(TaskItem(date = tomorrow, title = "بدون یادآوری", time = LocalTime.of(12, 0), reminder = false))
        repository.saveTask(TaskItem(date = tomorrow, title = "بدون ساعت", reminder = true))
        val anniversaryId = repository.saveAnniversary(
            Anniversary(title = "سالگرد", month = 1, day = 1, startYear = 1400, reminder = true),
        )

        scheduler.rescheduleAll()

        val alarms = plannerAlarms()
        // One task reminder + one anniversary reminder.
        assertEquals(2, alarms.size)
        val triggers = alarms.map { it.triggerAtTime }.sorted()
        assertEquals(tomorrowTrigger, triggers.first())
        assertEquals(
            ReminderScheduler.requestCode(ReminderKind.TASK, openId),
            alarms.first { it.triggerAtTime == tomorrowTrigger }.let { shadowOf(it.operation!!).requestCode },
        )
        // The anniversary fires at 09:00 on its next occurrence and is armed.
        val anniversaryAlarm = alarms.first { it.triggerAtTime != tomorrowTrigger }
        assertEquals(
            ReminderScheduler.requestCode(ReminderKind.ANNIVERSARY, anniversaryId),
            shadowOf(anniversaryAlarm.operation!!).requestCode,
        )
        val anniversaryLocal = java.time.Instant.ofEpochMilli(anniversaryAlarm.triggerAtTime)
            .atZone(ZoneId.systemDefault())
        assertEquals(9, anniversaryLocal.hour)
        assertEquals(0, anniversaryLocal.minute)

        // The daily midnight refresh is always armed.
        val midnight = midnightAlarm()
        assertNotNull(midnight)
        assertTrue(midnight!!.triggerAtTime > System.currentTimeMillis())
        // The past reminder date is well before now, never armed.
        assertTrue(pastTriggerDate < System.currentTimeMillis())
    }

    @Test
    fun `rescheduling cancels alarms of deleted or completed items and re-arms the rest`() = runBlocking {
        val (tomorrow, tomorrowTrigger) = futureDateTime(1, LocalTime.of(8, 0))
        val (dayAfter, dayAfterTrigger) = futureDateTime(2, LocalTime.of(8, 0))
        val firstId = repository.saveTask(TaskItem(date = tomorrow, title = "اول", time = LocalTime.of(8, 0)))
        val secondId = repository.saveTask(TaskItem(date = dayAfter, title = "دوم", time = LocalTime.of(8, 0)))
        scheduler.rescheduleAll()
        assertEquals(setOf(tomorrowTrigger, dayAfterTrigger), plannerAlarms().map { it.triggerAtTime }.toSet())

        // Completing the first task and deleting the second leaves no reminder alarms.
        repository.setTaskDone(firstId, true)
        repository.deleteTask(secondId)
        scheduler.rescheduleAll()
        assertTrue("no reminder may stay armed", plannerAlarms().isEmpty())
        assertNotNull("midnight refresh stays armed", midnightAlarm())
    }

    @Test
    fun `the evening nudge fires only on a work day with planned work and zero logged minutes`() = runBlocking {
        // Pick a Saturday..Wednesday so the assertion holds whatever day the test runs.
        val workDay = generateSequence(LocalDate.now(ZoneId.systemDefault())) { it.plusDays(1) }
            .first { ReminderRule.isWorkDay(it) }

        // No work task planned: nothing to nag about.
        assertTrue(!delivery.deliver(ReminderKind.WORK_LOG, ReminderRule.WORK_LOG_ITEM_ID, workDay))
        assertTrue(shadowOf(notificationManager).allNotifications.isEmpty())

        // A planned work task with no logged time triggers the nudge.
        val taskId = repository.saveTask(
            TaskItem(date = workDay, title = "کار عقب‌افتاده", work = true, estimateMinutes = 60),
        )
        assertTrue(delivery.deliver(ReminderKind.WORK_LOG, ReminderRule.WORK_LOG_ITEM_ID, workDay))
        val posted = shadowOf(notificationManager).allNotifications.single()
        assertEquals(
            "امروز کاری ثبت نکردی",
            posted.extras.getCharSequence("android.title").toString(),
        )
        assertEquals(
            ReminderNotifier.WORK_LOG_NOTIFICATION_ID,
            shadowOf(notificationManager).activeNotifications.single().id,
        )
        notificationManager.cancelAll()

        // Thursday is a weekend: the same state must not notify.
        val thursday = generateSequence(workDay) { it.plusDays(1) }
            .first { it.dayOfWeek == java.time.DayOfWeek.THURSDAY }
        repository.saveTask(TaskItem(date = thursday, title = "کار پنجشنبه", work = true))
        assertTrue(!delivery.deliver(ReminderKind.WORK_LOG, ReminderRule.WORK_LOG_ITEM_ID, thursday))
        val friday = thursday.plusDays(1)
        repository.saveTask(TaskItem(date = friday, title = "کار جمعه", work = true))
        assertTrue(!delivery.deliver(ReminderKind.WORK_LOG, ReminderRule.WORK_LOG_ITEM_ID, friday))
        assertTrue(shadowOf(notificationManager).allNotifications.isEmpty())

        // Logging some work clears the nudge for that day.
        repository.addWorkSession(repository.snapshot().tasks.first { it.id == taskId }, 25)
        assertTrue(!delivery.deliver(ReminderKind.WORK_LOG, ReminderRule.WORK_LOG_ITEM_ID, workDay))
        assertTrue(shadowOf(notificationManager).allNotifications.isEmpty())

        // Turning the setting off also silences it, even with zero logged work.
        val logged = repository.snapshot().tasks.first { it.id == taskId }
        repository.saveTask(logged.copy(loggedMinutes = 0, workStartedAt = null))
        settingsRepository.setWorkLogReminderEnabled(false)
        assertTrue(!delivery.deliver(ReminderKind.WORK_LOG, ReminderRule.WORK_LOG_ITEM_ID, workDay))
        assertTrue(shadowOf(notificationManager).allNotifications.isEmpty())
        // Restore the default: SettingsRepository's DataStore is a process-wide
        // singleton, so a change here would leak into the other tests.
        settingsRepository.setWorkLogReminderEnabled(true)
    }

    @Test
    fun `the work log nudge is armed for the next work day and disappears when disabled`() = runBlocking {
        scheduler.rescheduleAll()

        val workAlarms = reminderAlarms().filter { it.kind() == ReminderKind.WORK_LOG }
        assertEquals(1, workAlarms.size)
        val nudge = Instant.ofEpochMilli(workAlarms.single().triggerAtTime)
            .atZone(ZoneId.systemDefault())
        assertEquals(ReminderRule.WORK_LOG_HOUR, nudge.hour)
        assertEquals(0, nudge.minute)
        assertTrue("no nudge on Thursday/Friday", ReminderRule.isWorkDay(nudge.toLocalDate()))

        // Thursday 20:00 is never used, so the next nudge skips to Saturday.
        val next = ReminderRule.nextWorkLogReminder(Instant.now(), ZoneId.systemDefault())
        assertNotNull(next)
        assertTrue(ReminderRule.isWorkDay(next!!.date))

        settingsRepository.setWorkLogReminderEnabled(false)
        scheduler.rescheduleAll()
        assertTrue(
            "disabling the setting must remove the nudge",
            reminderAlarms().none { it.kind() == ReminderKind.WORK_LOG },
        )
        // Restore the default so the change does not leak into other tests.
        settingsRepository.setWorkLogReminderEnabled(true)
    }

    @Test
    fun `firing a task reminder posts a high-priority notification with a done action`() = runBlocking {
        val (day, _) = futureDateTime(1, LocalTime.of(9, 0))
        val id = repository.saveTask(
            TaskItem(date = day, title = "خرید هدیه", note = "برای تولد", time = LocalTime.of(9, 0)),
        )
        assertTrue(delivery.deliver(ReminderKind.TASK, id, day))

        val posted = shadowOf(notificationManager).allNotifications
        assertEquals(1, posted.size)
        val notification = posted.single()
        assertEquals("خرید هدیه", notification.extras.getCharSequence("android.title").toString())
        assertTrue(notification.extras.getCharSequence("android.text").toString().contains("۰۹:۰۰"))
        assertEquals(1, notification.actions.size)
        assertEquals("انجام شد", notification.actions[0].title.toString())
        assertEquals(
            ReminderReceiver.ACTION_MARK_DONE,
            shadowOf(notification.actions[0].actionIntent).savedIntent.action,
        )
    }

    @Test
    fun `a stale reminder for a completed or deleted task is not posted`() = runBlocking {
        val (day, _) = futureDateTime(1, LocalTime.of(9, 0))
        val doneId = repository.saveTask(TaskItem(date = day, title = "انجامشده", time = LocalTime.of(9, 0), done = true))
        val deletedId = repository.saveTask(TaskItem(date = day, title = "حذفشده", time = LocalTime.of(9, 0)))
        repository.deleteTask(deletedId)

        assertTrue(!delivery.deliver(ReminderKind.TASK, doneId, day))
        assertTrue(!delivery.deliver(ReminderKind.TASK, deletedId, day))
        assertTrue(!delivery.deliver(ReminderKind.TASK, "missing", day))
        assertTrue(shadowOf(notificationManager).allNotifications.isEmpty())
    }

    @Test
    fun `an anniversary reminder fires on its day and the done action ticks the task`() = runBlocking {
        val anniversaryDate = LocalDate.now(ZoneId.systemDefault())
        val jalali = ir.timeir.domain.calendar.JalaliDate.fromGregorian(anniversaryDate)
        val anniversaryId = repository.saveAnniversary(
            Anniversary(title = "تولد مامان", month = jalali.month, day = jalali.day, startYear = jalali.year - 3),
        )
        assertTrue(delivery.deliver(ReminderKind.ANNIVERSARY, anniversaryId, anniversaryDate))
        val posted = shadowOf(notificationManager).allNotifications.single()
        assertTrue(posted.extras.getCharSequence("android.title").toString().contains("تولد مامان"))
        val years = posted.extras.getCharSequence("android.bigText").toString()
        assertTrue("expected the year count in: $years", years.contains("۳ سال"))

        // A day that is not the anniversary is rejected.
        assertTrue(!delivery.deliver(ReminderKind.ANNIVERSARY, anniversaryId, anniversaryDate.plusDays(1)))

        // "Done" from the notification marks the task and dismisses its notification.
        val (day, _) = futureDateTime(1, LocalTime.of(9, 0))
        val taskId = repository.saveTask(TaskItem(date = day, title = "کار", time = LocalTime.of(9, 0)))
        delivery.deliver(ReminderKind.TASK, taskId, day)
        assertEquals(2, shadowOf(notificationManager).allNotifications.size)
        delivery.markTaskDone(taskId)
        assertTrue(repository.snapshot().tasks.first { it.id == taskId }.done)
        assertEquals(1, shadowOf(notificationManager).allNotifications.size)
    }
}
