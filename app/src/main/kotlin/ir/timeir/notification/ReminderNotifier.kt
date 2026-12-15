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

    private const val TASK_ID_BASE = 3_000
    private const val ANNIVERSARY_ID_BASE = 5_000
    private const val ID_MASK = 0x00FF_FFFF

    /** Stable notification id for a task, so marking it done cancels the right one. */
    fun taskNotificationId(taskId: String): Int = TASK_ID_BASE + (taskId.hashCode() and ID_MASK)

    /** Stable notification id for an anniversary reminder. */
    fun anniversaryNotificationId(anniversaryId: String): Int =
        ANNIVERSARY_ID_BASE + (anniversaryId.hashCode() and ID_MASK)

    // canPost() checks POST_NOTIFICATIONS/notification settings, so this is safe;
    // lint cannot see through that helper.
    @SuppressLint("MissingPermission")
    fun notifyTask(context: Context, task: TaskItem, triggerAt: Long) {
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
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(accent)
            .setContentTitle(task.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(triggerAt)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openDateIntent(context, task.date, id))
            .addAction(0, doneLabel, doneIntent)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    @SuppressLint("MissingPermission")
    fun notifyAnniversary(context: Context, anniversary: Anniversary, date: LocalDate, years: Int) {
        if (!NotificationChannels.canPost(context)) return
        val title = context.getString(R.string.reminder_anniversary_title, anniversary.title)
        val body = buildString {
            append(context.getString(R.string.reminder_anniversary_body, DateFormatters.jalaliDayMonth(dayOf(date))))
            if (years > 0) {
                append('\n')
                append(context.getString(R.string.reminder_anniversary_years, PersianDigits.toPersian(years)))
            }
        }
        val id = anniversaryNotificationId(anniversary.id)
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openDateIntent(context, date, id))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /**
     * Evening nudge posted when work tasks were planned for today but no work
     * was logged. Never fires Thursday/Friday (see `ReminderRule`).
     */
    @SuppressLint("MissingPermission")
    fun notifyNoWork(context: Context, date: LocalDate) {
        if (!NotificationChannels.canPost(context)) return
        val title = context.getString(R.string.reminder_no_work_title)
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
            .setContentTitle(context.getString(R.string.reminder_test_title))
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
     * Women's health cycle reminder (period approaching, PMS window starting or
     * fertile window starting). Uses its own default-importance channel and
     * private lock-screen visibility; tapping it opens the health screen.
     */
    @SuppressLint("MissingPermission")
    fun notifyHealth(context: Context, kind: ReminderKind) {
        if (!NotificationChannels.canPost(context)) return
        val (id, titleRes, bodyRes) = when (kind) {
            ReminderKind.PERIOD -> Triple(
                PERIOD_NOTIFICATION_ID,
                R.string.reminder_period_title,
                R.string.reminder_period_body,
            )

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
        val title = context.getString(titleRes)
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
