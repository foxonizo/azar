package ir.timeir.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import ir.timeir.R
import ir.timeir.data.HealthRepository
import ir.timeir.data.PhotoStore
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.health.CycleCalculator
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.domain.planner.ReminderRule
import ir.timeir.domain.planner.TaskItem
import ir.timeir.notification.AlarmPlayer
import ir.timeir.notification.NotificationChannels
import ir.timeir.notification.ReminderNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    private lateinit var healthDataStore: DataStore<Preferences>
    private lateinit var repository: PlannerRepository
    private lateinit var healthRepository: HealthRepository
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
        healthDataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(tempFolder.root, "health.preferences_pb")
        }
        healthRepository = HealthRepository(context, dataStore = healthDataStore)
        settingsRepository = SettingsRepository(context)
        runBlocking {
            settingsRepository.setWorkLogReminderEnabled(true)
            settingsRepository.setWomenHealthEnabled(false)
            settingsRepository.setPeriodReminderEnabled(true)
            settingsRepository.setPmsReminderEnabled(true)
            settingsRepository.setFertilityReminderEnabled(true)
        }
        scheduler = ReminderScheduler(context, repository, settingsRepository, healthRepository)
        delivery = ReminderDelivery(context, repository, settingsRepository, healthRepository)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun notificationTitle(base: String): String = context.getString(
        R.string.reminder_labeled_title,
        context.getString(R.string.label_notification),
        base,
    )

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

    private val healthKinds = setOf(ReminderKind.PERIOD, ReminderKind.PMS, ReminderKind.FERTILITY)

    private fun healthAlarms() = reminderAlarms().filter { it.kind() in healthKinds }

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
            notificationTitle("امروز کاری ثبت نکردی"),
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
    fun `cycle reminders are armed only while women health is enabled and follow its switches`() = runBlocking {
        val today = LocalDate.now(ZoneId.systemDefault())
        healthRepository.saveLog(HealthLog(date = today, flow = FlowLevel.MEDIUM))

        // Feature off (default): no cycle alarms are armed even with data.
        scheduler.rescheduleAll()
        assertTrue(healthAlarms().isEmpty())

        settingsRepository.setWomenHealthEnabled(true)
        scheduler.rescheduleAll()
        val armed = healthAlarms()
        assertEquals(healthKinds, armed.map { it.kind() }.toSet())
        // The period check-in is armed for three consecutive days; plus PMS and fertility.
        assertEquals(3, armed.count { it.kind() == ReminderKind.PERIOD })
        assertEquals(5, armed.size)
        armed.forEach { alarm ->
            val local = Instant.ofEpochMilli(alarm.triggerAtTime).atZone(ZoneId.systemDefault())
            assertEquals(CycleCalculator.REMINDER_HOUR, local.hour)
            assertEquals(0, local.minute)
            assertTrue("cycle reminders must be in the future", alarm.triggerAtTime > System.currentTimeMillis())
        }
        // Declining the first check-in day removes only that day's alarm.
        healthRepository.declinePeriodCheck(today.plusDays(28))
        scheduler.rescheduleAll()
        assertEquals(2, healthAlarms().count { it.kind() == ReminderKind.PERIOD })

        // Turning only the PMS reminder off removes only its alarm.
        settingsRepository.setPmsReminderEnabled(false)
        scheduler.rescheduleAll()
        assertEquals(
            setOf(ReminderKind.PERIOD, ReminderKind.FERTILITY),
            healthAlarms().map { it.kind() }.toSet(),
        )

        // Turning the master switch off cancels everything health related.
        settingsRepository.setWomenHealthEnabled(false)
        settingsRepository.setPmsReminderEnabled(true)
        scheduler.rescheduleAll()
        assertTrue(healthAlarms().isEmpty())
    }

    @Test
    fun `firing cycle reminders posts private health notifications only on the predicted day`() = runBlocking {
        val today = LocalDate.now(ZoneId.systemDefault())
        settingsRepository.setWomenHealthEnabled(true)

        // Period check-in: the predicted next period starts today (last start =
        // today - 28), so today is the first of the three check-in days.
        healthRepository.saveLog(HealthLog(date = today.minusDays(28), flow = FlowLevel.MEDIUM))
        assertTrue(delivery.deliver(ReminderKind.PERIOD, CycleCalculator.periodCheckItemId(today), today))
        val period = shadowOf(notificationManager).activeNotifications.single()
        assertEquals(ReminderNotifier.PERIOD_NOTIFICATION_ID, period.id)
        assertEquals(NotificationChannels.HEALTH, period.notification.channelId)
        assertEquals(
            notificationTitle("پریود شما شروع شد؟"),
            period.notification.extras.getCharSequence("android.title").toString(),
        )
        assertEquals(2, period.notification.actions.size)
        assertEquals("بله", period.notification.actions[0].title.toString())
        assertEquals("نه", period.notification.actions[1].title.toString())
        val yesIntent = shadowOf(period.notification.actions[0].actionIntent).savedIntent
        val noIntent = shadowOf(period.notification.actions[1].actionIntent).savedIntent
        assertEquals(ReminderReceiver.ACTION_PERIOD_CHECK_YES, yesIntent.action)
        assertEquals(ReminderReceiver.ACTION_PERIOD_CHECK_NO, noIntent.action)
        assertEquals(today.toString(), yesIntent.getStringExtra(ReminderReceiver.EXTRA_PERIOD_DATE))
        assertEquals(today.toString(), noIntent.getStringExtra(ReminderReceiver.EXTRA_PERIOD_DATE))
        // A stale alarm on another day is rejected.
        assertTrue(!delivery.deliver(ReminderKind.PERIOD, CycleCalculator.periodCheckItemId(today.plusDays(1)), today.plusDays(1)))
        assertTrue(!delivery.deliver(ReminderKind.PERIOD, CycleCalculator.periodCheckItemId(today.minusDays(1)), today.minusDays(1)))
        notificationManager.cancelAll()

        // PMS reminder: PMS starts today => next period = today + 5 => last start = today - 23.
        healthRepository.saveLog(HealthLog(date = today.minusDays(23), flow = FlowLevel.MEDIUM))
        assertTrue(delivery.deliver(ReminderKind.PMS, CycleCalculator.PMS_ITEM_ID, today))
        val pms = shadowOf(notificationManager).activeNotifications.single()
        assertEquals(ReminderNotifier.PMS_NOTIFICATION_ID, pms.id)
        assertEquals(
            notificationTitle("علائم پیش از قاعدگی (PMS)"),
            pms.notification.extras.getCharSequence("android.title").toString(),
        )
        // The same day is not a fertility reminder day.
        assertTrue(!delivery.deliver(ReminderKind.FERTILITY, CycleCalculator.FERTILITY_ITEM_ID, today))
        notificationManager.cancelAll()

        // Fertility reminder: fertile window starts today => last start = today - 9
        // (with the earlier logs this cycle is 14 days, below the plausible range,
        // so the 28-day profile default stays in use).
        healthRepository.saveLog(HealthLog(date = today.minusDays(9), flow = FlowLevel.MEDIUM))
        assertTrue(delivery.deliver(ReminderKind.FERTILITY, CycleCalculator.FERTILITY_ITEM_ID, today))
        val fertility = shadowOf(notificationManager).activeNotifications.single()
        assertEquals(ReminderNotifier.FERTILITY_NOTIFICATION_ID, fertility.id)
        assertEquals(
            notificationTitle("پنجرهٔ باروری شروع شد"),
            fertility.notification.extras.getCharSequence("android.title").toString(),
        )
        notificationManager.cancelAll()

        // Turning the fertility switch or the master switch off silences it.
        settingsRepository.setFertilityReminderEnabled(false)
        assertTrue(!delivery.deliver(ReminderKind.FERTILITY, CycleCalculator.FERTILITY_ITEM_ID, today))
        settingsRepository.setFertilityReminderEnabled(true)
        settingsRepository.setWomenHealthEnabled(false)
        assertTrue(!delivery.deliver(ReminderKind.FERTILITY, CycleCalculator.FERTILITY_ITEM_ID, today))
        assertTrue(shadowOf(notificationManager).activeNotifications.isEmpty())
    }

    @Test
    fun `answering the period check-in starts the cycle on yes and sends care after three no days`() = runBlocking {
        val today = LocalDate.now(ZoneId.systemDefault())
        val zone = ZoneId.systemDefault()
        settingsRepository.setWomenHealthEnabled(true)

        // --- "Yes" on the predicted start day starts a new cycle from today.
        healthRepository.saveLog(HealthLog(date = today.minusDays(28), flow = FlowLevel.MEDIUM))
        assertTrue(delivery.deliver(ReminderKind.PERIOD, CycleCalculator.periodCheckItemId(today), today))
        assertEquals(1, shadowOf(notificationManager).activeNotifications.size)

        assertTrue(delivery.respondToPeriodCheck(today, started = true))
        // The check-in notification is dismissed and the period is logged on today.
        assertTrue(shadowOf(notificationManager).activeNotifications.isEmpty())
        val snapshot = healthRepository.snapshot()
        assertEquals(FlowLevel.MEDIUM, snapshot.logOn(today)?.flow)
        val afterYes = CycleCalculator.analyze(snapshot, today)
        assertEquals(today, afterYes.lastPeriodStart)
        assertEquals(today, afterYes.lastPeriodEnd)
        assertEquals(1, afterYes.currentCycleDay)
        assertEquals(today.plusDays(28), afterYes.upcomingPeriodStart)
        // After logging the period, the old check-in window no longer accepts answers.
        assertTrue(!delivery.respondToPeriodCheck(today, started = false))
        // Predictions moved to the new cycle: the next check-ins are 28..30 days later.
        val afterYesCheckIns = CycleCalculator.upcomingReminders(
            snapshot, Instant.now(), zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
        )
        assertEquals(
            listOf(today.plusDays(28), today.plusDays(29), today.plusDays(30)),
            afterYesCheckIns.map { it.date },
        )

        // --- "No" path with fresh logs: the predicted period started two days ago,
        // so today is the third (last) check-in day.
        snapshot.logs.forEach { healthRepository.deleteLog(it.date) }
        healthRepository.saveLog(HealthLog(date = today.minusDays(30), flow = FlowLevel.MEDIUM))
        val firstDay = today.minusDays(2)
        val secondDay = today.minusDays(1)

        assertTrue(delivery.respondToPeriodCheck(firstDay, started = false))
        assertTrue(healthRepository.snapshot().hasDeclinedPeriodCheck(firstDay))
        assertNull(healthRepository.snapshot().logOn(firstDay))
        assertTrue("no care message on the first 'No'", shadowOf(notificationManager).activeNotifications.isEmpty())
        // Repeating "No" for an already declined day is ignored, and its alarm is not delivered.
        assertTrue(!delivery.respondToPeriodCheck(firstDay, started = false))
        assertTrue(!delivery.deliver(ReminderKind.PERIOD, CycleCalculator.periodCheckItemId(firstDay), firstDay))

        assertTrue(delivery.respondToPeriodCheck(secondDay, started = false))
        assertTrue("no care message on the second 'No'", shadowOf(notificationManager).activeNotifications.isEmpty())

        // The third "No" posts the gentle care notification.
        assertTrue(delivery.respondToPeriodCheck(today, started = false))
        val care = shadowOf(notificationManager).activeNotifications.single()
        assertEquals(ReminderNotifier.PERIOD_CARE_NOTIFICATION_ID, care.id)
        assertEquals(NotificationChannels.HEALTH, care.notification.channelId)
        assertEquals(notificationTitle("حالت خوبه؟"), care.notification.extras.getCharSequence("android.title").toString())
        assertTrue(
            "care body must suggest checking on herself / a doctor",
            care.notification.extras.getCharSequence("android.text").toString().contains("پزشک"),
        )
        assertTrue(healthRepository.snapshot().hasDeclinedPeriodCheck(today))
        assertNull("'No' must not log a period", healthRepository.snapshot().logOn(today))
        // All three days are declined, so no check-in alarm remains for this prediction.
        assertTrue(
            CycleCalculator.upcomingReminders(
                healthRepository.snapshot(), Instant.now(), zone, pmsReminder = false, fertilityReminder = false,
            ).isEmpty(),
        )

        // Logging a period on the last declined day (e.g. answered "Yes" later
        // from the app) starts a cycle from that day and clears that day's decline.
        healthRepository.saveLog(HealthLog(date = today, flow = FlowLevel.LIGHT))
        val startedLater = healthRepository.snapshot()
        assertTrue("the decline of the logged day must be cleared", !startedLater.hasDeclinedPeriodCheck(today))
        val restarted = CycleCalculator.analyze(startedLater, today)
        assertEquals(today, restarted.lastPeriodStart)
        // The previous period started 30 days ago, so the observed 30-day cycle is used.
        assertEquals(today.plusDays(30), restarted.upcomingPeriodStart)

        // With the feature switched off, responses are ignored.
        settingsRepository.setWomenHealthEnabled(false)
        assertTrue(!delivery.respondToPeriodCheck(today, started = true))
    }

    @Test
    fun `alarm reminders use the alarm channel label and separate stop action`() = runBlocking {
        val time = LocalTime.of(9, 0)
        val (day, _) = futureDateTime(1, time)
        val stop = context.getString(R.string.reminder_stop_alarm)
        val done = context.getString(R.string.reminder_done)

        val alarmId = repository.saveTask(
            TaskItem(date = day, title = "زنگ تمرین", time = time, reminder = false, alarm = true),
        )
        assertTrue(delivery.deliver(ReminderKind.TASK, alarmId, day))
        val alarmNote = shadowOf(notificationManager).allNotifications.single()
        assertEquals(NotificationChannels.ALARMS, alarmNote.channelId)
        assertEquals(
            context.getString(
                R.string.reminder_labeled_title,
                context.getString(R.string.label_alarm),
                "زنگ تمرین",
            ),
            alarmNote.extras.getCharSequence("android.title").toString(),
        )
        assertEquals(2, alarmNote.actions.size)
        assertEquals(stop, alarmNote.actions[0].title.toString())
        assertEquals(done, alarmNote.actions[1].title.toString())
        assertEquals(
            ReminderReceiver.ACTION_STOP_ALARM,
            shadowOf(alarmNote.actions[0].actionIntent).savedIntent.action,
        )
        notificationManager.cancelAll()
        AlarmPlayer.stop()

        // Both options: the title says so and the alarm card still has stop + done.
        val bothId = repository.saveTask(
            TaskItem(date = day, title = "هر دو", time = time, reminder = true, alarm = true),
        )
        assertTrue(delivery.deliver(ReminderKind.TASK, bothId, day))
        val both = shadowOf(notificationManager).allNotifications.single()
        assertEquals(NotificationChannels.ALARMS, both.channelId)
        assertEquals(
            context.getString(
                R.string.reminder_labeled_title,
                context.getString(R.string.label_alarm_and_notification),
                "هر دو",
            ),
            both.extras.getCharSequence("android.title").toString(),
        )
        assertEquals(2, both.actions.size)
        notificationManager.cancelAll()
        AlarmPlayer.stop()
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
        assertEquals(notificationTitle("خرید هدیه"), notification.extras.getCharSequence("android.title").toString())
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
