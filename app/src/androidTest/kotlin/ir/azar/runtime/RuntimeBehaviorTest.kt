package ir.azar.runtime

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.azar.R
import ir.azar.AzarApp
import ir.azar.domain.calendar.JalaliDate
import ir.azar.domain.format.DateFormatters
import ir.azar.domain.format.PersianDigits
import ir.azar.domain.health.FlowLevel
import ir.azar.domain.health.HealthLog
import ir.azar.domain.planner.Anniversary
import ir.azar.domain.planner.ReminderKind
import ir.azar.domain.planner.TaskColor
import ir.azar.domain.planner.TaskItem
import ir.azar.notification.DateNotification
import ir.azar.notification.NotificationChannels
import ir.azar.notification.ReminderNotifier
import ir.azar.reminder.ReminderReceiver
import ir.azar.reminder.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * On-device checks for the parts a JVM test cannot exercise: the real
 * NotificationManager, the real AlarmManager, exact alarms firing through the
 * manifest receiver, and the custom-view date notification.
 */
@RunWith(AndroidJUnit4::class)
class RuntimeBehaviorTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val app: AzarApp get() = context as AzarApp
    private val container get() = app.container
    private val manager: NotificationManager get() = context.getSystemService(NotificationManager::class.java)
    private val alarmManager: AlarmManager get() = context.getSystemService(AlarmManager::class.java)

    private val createdTasks = ArrayList<String>()
    private val createdAnniversaries = ArrayList<String>()

    @Before
    fun setUp() {
        // On Android 13+ the notification permission must be granted for these
        // checks; the instrumentation runs in the app's process, so grant it.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
                .close()
            Thread.sleep(500)
        }
        NotificationChannels.ensure(context)
        manager.cancelAll()
        assertTrue("notifications must be allowed for these device checks", NotificationChannels.canPost(context))
    }

    @After
    fun tearDown() {
        runBlocking {
            createdTasks.forEach { container.plannerRepository.deleteTask(it) }
            createdAnniversaries.forEach { container.plannerRepository.deleteAnniversary(it) }
        }
        manager.cancelAll()
    }

    private suspend fun awaitNotification(id: Int, present: Boolean, timeoutMs: Long = 15_000): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val found = manager.activeNotifications.any { it.id == id }
            if (found == present) return true
            delay(100)
        }
        return false
    }

    private fun notificationFor(id: Int): Notification =
        manager.activeNotifications.first { it.id == id }.notification

    @Test
    fun channels_have_the_expected_importance() {
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            manager.getNotificationChannel(NotificationChannels.REMINDERS)?.importance,
        )
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            manager.getNotificationChannel(NotificationChannels.DATE)?.importance,
        )
        assertEquals(
            NotificationManager.IMPORTANCE_DEFAULT,
            manager.getNotificationChannel(NotificationChannels.HEALTH)?.importance,
        )
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            manager.getNotificationChannel(NotificationChannels.ALARMS)?.importance,
        )
    }

    @Test
    fun date_notification_uses_the_runtime_bitmap_icon_and_shamsi_title() = runBlocking {
        container.settingsRepository.setDateNotificationEnabled(true)
        container.dateNotification.update()

        assertTrue("date notification was not posted", awaitNotification(DateNotification.ID, present = true))
        val notification = notificationFor(DateNotification.ID)
        assertEquals(NotificationChannels.DATE, notification.channelId)
        assertEquals(
            "the small icon must be the drawn day bitmap",
            android.graphics.drawable.Icon.TYPE_BITMAP,
            notification.smallIcon.type,
        )
        assertTrue(
            "the ongoing notification must not be dismissible",
            notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
        )
        assertTrue(
            "the date notification must also set FLAG_NO_CLEAR",
            notification.flags and Notification.FLAG_NO_CLEAR != 0,
        )
        assertTrue(
            "the date notification must be silent",
            notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0 && notification.sound == null,
        )
        assertEquals(
            "the date card must rank with maximum priority",
            Notification.PRIORITY_MAX,
            notification.priority,
        )
        assertNotNull(
            "dismissing the card must trigger a restore intent",
            notification.deleteIntent,
        )
        assertFalse(
            "the ranking timestamp must stay hidden",
            notification.extras.getBoolean(Notification.EXTRA_SHOW_WHEN, true),
        )

        val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val today = JalaliDate.fromGregorian(LocalDate.now())
        assertTrue("unexpected title: $title", title.isNotBlank())
        assertTrue(
            "title should contain today's Persian day number: $title",
            title.contains(PersianDigits.toPersian(today.day)),
        )
    }

    @Test
    fun date_notification_reposts_itself_after_being_swiped_away() = runBlocking {
        container.settingsRepository.setDateNotificationEnabled(true)
        container.dateNotification.update()
        assertTrue("date notification was not posted", awaitNotification(DateNotification.ID, present = true))

        val deleteIntent = notificationFor(DateNotification.ID).deleteIntent
        assertNotNull("dismissing the card must trigger a restore intent", deleteIntent)

        // Simulate the user swiping the card away, then the system firing its
        // delete intent: the card must come straight back.
        manager.cancel(DateNotification.ID)
        assertTrue(
            "date notification should be gone after dismissal",
            awaitNotification(DateNotification.ID, present = false),
        )
        deleteIntent!!.send()
        assertTrue(
            "date notification should restore itself after being swiped away",
            awaitNotification(DateNotification.ID, present = true),
        )
    }

    @Test
    fun task_reminder_notification_has_a_done_action_and_opens_the_tasks_day() = runBlocking {
        val today = LocalDate.now()
        val task = TaskItem(
            id = "manual-1",
            date = today,
            title = "خرید هدیه",
            time = java.time.LocalTime.of(17, 30),
            reminder = true,
        )
        ReminderNotifier.notifyTask(context, task, System.currentTimeMillis())

        val id = ReminderNotifier.taskNotificationId("manual-1")
        assertTrue("task reminder was not posted", awaitNotification(id, present = true))
        val notification = notificationFor(id)
        assertEquals(NotificationChannels.REMINDERS, notification.channelId)
        assertEquals(Notification.CATEGORY_REMINDER, notification.category)
        assertEquals(
            context.getString(
                R.string.reminder_labeled_title,
                context.getString(R.string.label_notification),
                "خرید هدیه",
            ),
            notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
        assertTrue(
            "body should contain the time",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().contains("۱۷:۳۰"),
        )
        assertEquals(1, notification.actions.size)
        assertEquals(context.getString(R.string.reminder_done), notification.actions[0].title.toString())

        // The "done" action points at ReminderReceiver with MARK_DONE.
        val donePending = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_MARK_DONE),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotNull("done action PendingIntent should exist", donePending)
        assertEquals(donePending, notification.actions[0].actionIntent)

        // Tapping the notification opens MainActivity on today's board.
        val expectedOpen = PendingIntent.getActivity(
            context,
            id,
            Intent(context, ir.azar.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ir.azar.MainActivity.EXTRA_OPEN_DATE, today.toString())
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotNull("content PendingIntent should exist", expectedOpen)
        assertEquals(expectedOpen, notification.contentIntent)
    }

    @Test
    fun task_reminder_fires_through_exact_alarm_and_done_action_completes_it() = runBlocking {
        val zone = ZoneId.systemDefault()
        // A wall-clock time 6 seconds from now, rounded down to the second.
        val trigger = ZonedDateTime.now(zone).plusSeconds(6).withNano(0)
        val date = trigger.toLocalDate()
        if (date != LocalDate.now(zone)) return@runBlocking // midnight window: skip rather than flake
        val time = trigger.toLocalTime()

        val id = container.plannerRepository.saveTask(
            TaskItem(date = date, title = "یادآوری تستی دستگاه", time = time, reminder = true, color = TaskColor.ROSE),
        )
        createdTasks += id
        container.reminderScheduler.rescheduleAll()
        assertTrue("exact alarms must be allowed for this check", canScheduleExact())

        val notificationId = ReminderNotifier.taskNotificationId(id)
        assertTrue(
            "task reminder notification did not arrive",
            awaitNotification(notificationId, present = true, timeoutMs = 25_000),
        )
        val notification = notificationFor(notificationId)
        assertEquals(
            context.getString(
                R.string.reminder_labeled_title,
                context.getString(R.string.label_notification),
                "یادآوری تستی دستگاه",
            ),
            notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
        assertTrue(
            "body should contain the reminder time",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                .contains(DateFormatters.time(time.hour, time.minute)),
        )

        // Tapping "done" marks the task done and removes its notification.
        context.sendBroadcast(
            Intent(context, ReminderReceiver::class.java)
                .setAction(ReminderReceiver.ACTION_MARK_DONE)
                .putExtra(ReminderReceiver.EXTRA_TASK_ID, id),
        )
        assertTrue(
            "notification should be cancelled after marking done",
            awaitNotification(notificationId, present = false, timeoutMs = 8_000),
        )
        val deadline = System.currentTimeMillis() + 5_000
        var done = false
        while (System.currentTimeMillis() < deadline && !done) {
            done = container.plannerRepository.snapshot().tasks.firstOrNull { it.id == id }?.done == true
            if (!done) delay(150)
        }
        assertTrue("task must be marked done", done)
    }

    @Test
    fun anniversary_reminder_is_posted_for_its_day_only() = runBlocking {
        val today = LocalDate.now()
        val jalali = JalaliDate.fromGregorian(today)
        val id = container.plannerRepository.saveAnniversary(
            Anniversary(title = "سالگرد تستی", month = jalali.month, day = jalali.day, startYear = jalali.year - 2),
        )
        createdAnniversaries += id
        assertTrue(container.reminderDelivery.deliver(ReminderKind.ANNIVERSARY, id, today))
        val notificationId = ReminderNotifier.anniversaryNotificationId(id)
        assertTrue(awaitNotification(notificationId, present = true, timeoutMs = 8_000))
        val title = notificationFor(notificationId).extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        assertTrue("unexpected anniversary title: $title", title.contains("سالگرد تستی"))
        val big = notificationFor(notificationId).extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue("anniversary body should mention the years passed: $big", big.contains("۲ سال"))

        manager.cancel(notificationId)
        assertFalse(
            "a different day must not deliver the anniversary",
            container.reminderDelivery.deliver(ReminderKind.ANNIVERSARY, id, today.plusDays(1)),
        )
    }

    @Test
    fun alarm_reminder_is_labelled_as_an_alarm_with_a_stop_action() = runBlocking {
        val today = LocalDate.now()
        val task = TaskItem(
            id = "manual-alarm-1",
            date = today,
            title = "زنگ آزمایشی",
            time = java.time.LocalTime.of(7, 30),
            reminder = false,
            alarm = true,
        )
        ReminderNotifier.notifyTask(context, task, System.currentTimeMillis(), notify = false, ring = true)
        val id = ReminderNotifier.taskNotificationId("manual-alarm-1")
        assertTrue("alarm card was not posted", awaitNotification(id, present = true))
        val posted = notificationFor(id)
        assertEquals(NotificationChannels.ALARMS, posted.channelId)
        assertEquals(
            context.getString(
                R.string.reminder_labeled_title,
                context.getString(R.string.label_alarm),
                "زنگ آزمایشی",
            ),
            posted.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
        assertEquals(2, posted.actions.size)
        assertEquals(context.getString(R.string.reminder_stop_alarm), posted.actions[0].title.toString())
        assertEquals(context.getString(R.string.reminder_done), posted.actions[1].title.toString())
        manager.cancel(id)

        // With both options on, the user sees that it is both an alarm and a notification.
        ReminderNotifier.notifyTask(context, task, System.currentTimeMillis(), notify = true, ring = true)
        val both = notificationFor(id)
        assertEquals(NotificationChannels.ALARMS, both.channelId)
        assertEquals(
            context.getString(
                R.string.reminder_labeled_title,
                context.getString(R.string.label_alarm_and_notification),
                "زنگ آزمایشی",
            ),
            both.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
        manager.cancel(id)
    }

    @Test
    fun test_reminder_button_posts_an_immediate_notification() = runBlocking {
        assertTrue(container.sendTestReminder())
        assertTrue(awaitNotification(ReminderNotifier.TEST_NOTIFICATION_ID, present = true, timeoutMs = 8_000))
    }

    @Test
    fun reminder_scheduling_arms_alarms_for_future_items_and_midnight() = runBlocking {
        val trigger = ZonedDateTime.now(ZoneId.systemDefault()).plusDays(1)
            .withHour(10).withMinute(0).withSecond(0).withNano(0)
        val id = container.plannerRepository.saveTask(
            TaskItem(date = trigger.toLocalDate(), title = "آینده", time = trigger.toLocalTime(), reminder = true),
        )
        createdTasks += id
        container.reminderScheduler.rescheduleAll()

        val pi = PendingIntent.getBroadcast(
            context,
            ReminderScheduler.requestCode(ReminderKind.TASK, id),
            Intent(context, ReminderReceiver::class.java).setAction(ReminderScheduler.ACTION_REMINDER),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotNull("the reminder PendingIntent should have been created", pi)
        assertTrue(canScheduleExact())
        val midnight = PendingIntent.getBroadcast(
            context,
            ReminderScheduler.MIDNIGHT_REQUEST_CODE,
            Intent(context, ir.azar.reminder.MaintenanceReceiver::class.java).setAction(ReminderScheduler.ACTION_MIDNIGHT),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotNull("the daily midnight refresh alarm should exist", midnight)
    }

    @Test
    fun period_check_in_notification_actions_update_the_cycle_on_the_device() = runBlocking {
        val today = LocalDate.now(ZoneId.systemDefault())
        val health = container.healthRepository
        val originalEnabled = container.settingsRepository.settings.first().womenHealthEnabled
        try {
            health.snapshot().logs.forEach { health.deleteLog(it.date) }
            container.settingsRepository.setWomenHealthEnabled(true)
            container.settingsRepository.setPeriodReminderEnabled(true)
            // A single period 28 days ago => the next one is predicted today.
            health.saveLog(HealthLog(date = today.minusDays(28), flow = FlowLevel.MEDIUM))

            ReminderNotifier.notifyPeriodCheck(context, today, dayIndex = 0)
            assertTrue(
                "period check-in notification was not posted",
                awaitNotification(ReminderNotifier.PERIOD_NOTIFICATION_ID, present = true),
            )
            val posted = notificationFor(ReminderNotifier.PERIOD_NOTIFICATION_ID)
            assertEquals(2, posted.actions.size)
            assertEquals("بله", posted.actions[0].title.toString())
            assertEquals("نه", posted.actions[1].title.toString())

            // Trigger the real broadcast PendingIntent behind «بله», exactly like a
            // tap on the notification action would.
            posted.actions[0].actionIntent.send()
            val deadline = System.currentTimeMillis() + 10_000
            var loggedFlow: FlowLevel? = null
            while (System.currentTimeMillis() < deadline) {
                loggedFlow = health.snapshot().logOn(today)?.flow
                if (loggedFlow == FlowLevel.MEDIUM) break
                delay(100)
            }
            assertEquals("«بله» must log the period on today", FlowLevel.MEDIUM, loggedFlow)
            assertTrue(
                "the check-in notification must be dismissed after answering",
                awaitNotification(ReminderNotifier.PERIOD_NOTIFICATION_ID, present = false),
            )
            // The cycle now starts today: the next period is predicted 28 days later.
            val restarted = ir.azar.domain.health.CycleCalculator.analyze(health.snapshot(), today)
            assertEquals(today, restarted.lastPeriodStart)
            assertEquals(today.plusDays(28), restarted.upcomingPeriodStart)
        } finally {
            health.snapshot().logs.forEach { health.deleteLog(it.date) }
            container.settingsRepository.setWomenHealthEnabled(originalEnabled)
            container.refreshDerivedState()
            manager.cancelAll()
        }
    }

    private fun canScheduleExact(): Boolean =
        android.os.Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
}
