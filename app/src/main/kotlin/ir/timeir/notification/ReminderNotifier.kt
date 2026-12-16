package ir.timeir.notification

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ir.timeir.MainActivity
import ir.timeir.R
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.domain.planner.TaskItem
import ir.timeir.reminder.ReminderReceiver
import java.time.LocalDate

/**
 * Builds the notifications posted when a task or anniversary reminder fires,
 * plus the test reminder used from Settings. All of them use the high-importance
 * [NotificationChannels.REMINDERS] channel and open the planner day the
 * reminder belongs to when tapped.
 */
object ReminderNotifier {

    const val TEST_NOTIFICATION_ID = 3999
    const val WORK_LOG_NOTIFICATION_ID = 4999
    const val PERIOD_NOTIFICATION_ID = 6001
    const val PMS_NOTIFICATION_ID = 6002
    const val FERTILITY_NOTIFICATION_ID = 6003
    const val PERIOD_CARE_NOTIFICATION_ID = 6004

    /** Request codes of the broadcast PendingIntents behind the check-in actions. */
    private const val PERIOD_CHECK_YES_REQUEST = 6101
    private const val PERIOD_CHECK_NO_REQUEST = 6102

    private const val TASK_ID_BASE = 3_000
    private const val ANNIVERSARY_ID_BASE = 5_000
    private const val ID_MASK = 0x00FF_FFFF

    /** Stable notification id for a task, so marking it done cancels the right one. */
    fun taskNotificationId(taskId: String): Int = TASK_ID_BASE + (taskId.hashCode() and ID_MASK)

    /** Stable notification id for an anniversary reminder. */
    fun anniversaryNotificationId(anniversaryId: String): Int =
        ANNIVERSARY_ID_BASE + (anniversaryId.hashCode() and ID_MASK)

    /** Prefix a reminder title with whether it arrived as an alarm and/or a notification. */
    private fun labeledTitle(context: Context, baseTitle: String, notify: Boolean, ring: Boolean): String {
        val label = when {
            ring && notify -> context.getString(R.string.label_alarm_and_notification)
            ring -> context.getString(R.string.label_alarm)
            else -> context.getString(R.string.label_notification)
        }
        return context.getString(R.string.reminder_labeled_title, label, baseTitle)
    }

    /** Broadcast PendingIntent that stops the ringing alarm and its alarm card. */
    private fun stopAlarmIntent(context: Context, notificationId: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            7_000 + (notificationId and 0xFFF),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_STOP_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    // canPost() checks POST_NOTIFICATIONS/notification settings, so this is safe;
    // lint cannot see through that helper.
    @SuppressLint("MissingPermission")
    fun notifyTask(
        context: Context,
        task: TaskItem,
        triggerAt: Long,
        /** Whether a notification was requested (the card also appears for an alarm-only reminder). */
        notify: Boolean = true,
        /** Whether the ringing alarm is active for this reminder. */
        ring: Boolean = false,
    ) {
        if (!NotificationChannels.canPost(context)) return
        val body = buildString {
            task.time?.let { append(context.getString(R.string.reminder_task_time, DateFormatters.time(it.hour, it.minute))) }
            if (task.note.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(task.note)
            }
        }.ifBlank { context.getString(R.string.reminder_task_fallback) }

        val id = taskNotificationId(task.id)
        val doneIntent = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_MARK_DONE
                putExtra(ReminderReceiver.EXTRA_TASK_ID, task.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val doneLabel = context.getString(R.string.reminder_done)
        val accent = accentColor(task.color)
        val builder = NotificationCompat.Builder(
            context,
            if (ring) NotificationChannels.ALARMS else NotificationChannels.REMINDERS,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(accent)
            .setContentTitle(labeledTitle(context, task.title, notify, ring))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(if (ring) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(triggerAt)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openDateIntent(context, task.date, id))
        if (ring) {
            builder.addAction(0, context.getString(R.string.reminder_stop_alarm), stopAlarmIntent(context, id))
            builder.setDeleteIntent(stopAlarmIntent(context, id))
        }
        builder.addAction(0, doneLabel, doneIntent)
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun notifyAnniversary(
        context: Context,
        anniversary: Anniversary,
        date: LocalDate,
        elapsed: Int,
        notify: Boolean = true,
        ring: Boolean = false,
    ) {
        if (!NotificationChannels.canPost(context)) return
        val monthly = anniversary.recurrence == ir.timeir.domain.planner.AnniversaryRecurrence.MONTHLY
        val title = labeledTitle(
            context,
            context.getString(
                if (monthly) R.string.reminder_monthly_title else R.string.reminder_anniversary_title,
                anniversary.title,
            ),
            notify,
            ring,
        )
        val body = buildString {
            append(context.getString(R.string.reminder_anniversary_body, DateFormatters.jalaliDayMonth(dayOf(date))))
            if (elapsed > 0) {
                append('\n')
                append(
                    context.getString(
                        if (monthly) R.string.reminder_anniversary_months else R.string.reminder_anniversary_years,
                        PersianDigits.toPersian(elapsed),
                    ),
                )
            }
        }
        val id = anniversaryNotificationId(anniversary.id)
        val builder = NotificationCompat.Builder(
            context,
            if (ring) NotificationChannels.ALARMS else NotificationChannels.REMINDERS,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(if (ring) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openDateIntent(context, date, id))
        if (ring) {
            builder.addAction(0, context.getString(R.string.reminder_stop_alarm), stopAlarmIntent(context, id))
            builder.setDeleteIntent(stopAlarmIntent(context, id))
        }
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    /**
     * Evening nudge posted when work tasks were planned for today but no work
     * was logged. Never fires Thursday/Friday (see `ReminderRule`).
     */
    @SuppressLint("MissingPermission")
    fun notifyNoWork(context: Context, date: LocalDate) {
        if (!NotificationChannels.canPost(context)) return
        val title = labeledTitle(context, context.getString(R.string.reminder_no_work_title), true, false)
        val body = context.getString(R.string.reminder_no_work_body)
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openDateIntent(context, date, WORK_LOG_NOTIFICATION_ID))
            .build()
        NotificationManagerCompat.from(context).notify(WORK_LOG_NOTIFICATION_ID, notification)
    }

    /** Immediate reminder notification triggered from Settings to verify setup. */
    @SuppressLint("MissingPermission")
    fun notifyTest(context: Context) {
        if (!NotificationChannels.canPost(context)) return
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(labeledTitle(context, context.getString(R.string.reminder_test_title), true, false))
            .setContentText(context.getString(R.string.reminder_test_body))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(context.getString(R.string.reminder_test_body)),
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openDateIntent(context, LocalDate.now(), TEST_NOTIFICATION_ID))
            .build()
        NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
    }

    /**
     * Period check-in notification: "did your period start?" with «بله» / «نه»
     * action buttons. Shown on the predicted start day and the two days after.
     * [dayIndex] is 0 on the first day and 1/2 on the follow-up days.
     * «بله» logs the period on [date] (starting a new cycle from that day),
     * «نه» records the decline so the day is not asked again.
     */
    @SuppressLint("MissingPermission")
    fun notifyPeriodCheck(context: Context, date: LocalDate, dayIndex: Int) {
        if (!NotificationChannels.canPost(context)) return
        val title = labeledTitle(context, context.getString(R.string.reminder_period_check_title), true, false)
        val bodyRes = if (dayIndex == 0) {
            R.string.reminder_period_check_body_first
        } else {
            R.string.reminder_period_check_body_next
        }
        val body = context.getString(bodyRes)
        val yesIntent = PendingIntent.getBroadcast(
            context,
            PERIOD_CHECK_YES_REQUEST,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_PERIOD_CHECK_YES
                putExtra(ReminderReceiver.EXTRA_PERIOD_DATE, date.toString())
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val noIntent = PendingIntent.getBroadcast(
            context,
            PERIOD_CHECK_NO_REQUEST,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_PERIOD_CHECK_NO
                putExtra(ReminderReceiver.EXTRA_PERIOD_DATE, date.toString())
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, NotificationChannels.HEALTH)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openHealthIntent(context, PERIOD_NOTIFICATION_ID))
            .addAction(0, context.getString(R.string.reminder_period_check_yes), yesIntent)
            .addAction(0, context.getString(R.string.reminder_period_check_no), noIntent)
            .build()
        NotificationManagerCompat.from(context).notify(PERIOD_NOTIFICATION_ID, notification)
    }

    /**
     * Gentle follow-up posted when the third (last) check-in day was answered
     * "No": reminds the user to look after herself and seek advice if she does
     * not feel well.
     */
    @SuppressLint("MissingPermission")
    fun notifyPeriodCare(context: Context) {
        if (!NotificationChannels.canPost(context)) return
        val title = labeledTitle(context, context.getString(R.string.reminder_period_care_title), true, false)
        val body = context.getString(R.string.reminder_period_care_body)
        val notification = NotificationCompat.Builder(context, NotificationChannels.HEALTH)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openHealthIntent(context, PERIOD_CARE_NOTIFICATION_ID))
            .build()
        NotificationManagerCompat.from(context).notify(PERIOD_CARE_NOTIFICATION_ID, notification)
    }

    /**
     * Women's health cycle reminder for the PMS and fertile windows. Uses the
     * default-importance health channel and private lock-screen visibility;
     * tapping it opens the health screen. (The period reminder has its own
     * yes/no check-in notification, see [notifyPeriodCheck].)
     */
    @SuppressLint("MissingPermission")
    fun notifyHealth(context: Context, kind: ReminderKind) {
        if (!NotificationChannels.canPost(context)) return
        val (id, titleRes, bodyRes) = when (kind) {
            ReminderKind.PMS -> Triple(
                PMS_NOTIFICATION_ID,
                R.string.reminder_pms_title,
                R.string.reminder_pms_body,
            )

            ReminderKind.FERTILITY -> Triple(
                FERTILITY_NOTIFICATION_ID,
                R.string.reminder_fertility_title,
                R.string.reminder_fertility_body,
            )

            else -> return
        }
        val title = labeledTitle(context, context.getString(titleRes), true, false)
        val body = context.getString(bodyRes)
        val notification = NotificationCompat.Builder(context, NotificationChannels.HEALTH)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openHealthIntent(context, id))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun cancel(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    /** Opens the women's health screen directly. */
    fun openHealthIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_HEALTH, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Opens the app directly on the board of [date]. Each date gets its own
     * PendingIntent so tapping different reminders never reuses an old extra.
     */
    fun openDateIntent(context: Context, date: LocalDate, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_DATE, date.toString())
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Opens the app on the **day summary** of [date] (three calendars, counts
     * and the day's events) instead of jumping straight to the planner board.
     */
    fun openSummaryIntent(context: Context, date: LocalDate, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_DATE, date.toString())
            putExtra(MainActivity.EXTRA_OPEN_SUMMARY, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun dayOf(date: LocalDate) = ir.timeir.domain.calendar.JalaliDate.fromGregorian(date)

    private fun accentColor(color: ir.timeir.domain.planner.TaskColor): Int = when (color) {
        ir.timeir.domain.planner.TaskColor.VIOLET -> 0xFF6D5DF6.toInt()
        ir.timeir.domain.planner.TaskColor.ROSE -> 0xFFFF7FA2.toInt()
        ir.timeir.domain.planner.TaskColor.PEACH -> 0xFFFFA94D.toInt()
        ir.timeir.domain.planner.TaskColor.MINT -> 0xFF2DBE9A.toInt()
        ir.timeir.domain.planner.TaskColor.SKY -> 0xFF3FA9F5.toInt()
    }
}
