package ir.azar.notification

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import ir.azar.R
import ir.azar.data.EventsRepository
import ir.azar.data.PlannerRepository
import ir.azar.data.SettingsRepository
import ir.azar.domain.calendar.HijriCalendar
import ir.azar.domain.calendar.JalaliDate
import ir.azar.domain.format.DateFormatters
import ir.azar.domain.format.PersianDigits
import ir.azar.domain.planner.PlannerQueries
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * The persistent ongoing notification that shows today's Shamsi date with a
 * dynamically drawn day-number icon.
 *
 * It is posted by [DateNotificationService] as the service's foreground
 * notification, which is what keeps it in the shade after the app is dismissed
 * from the recent-tasks list. Collapsed it shows only the Shamsi date in a
 * large bold font; when expanded it also shows the Gregorian and Hijri dates
 * and a summary of the day. Tapping it opens the day summary, which links on to
 * the full planning board.
 */
class DateNotification(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val eventsRepository: EventsRepository,
    private val plannerRepository: PlannerRepository,
) {
    private val appContext = context.applicationContext
    private val notificationManager = NotificationManagerCompat.from(appContext)

    // canPost() checks POST_NOTIFICATIONS/notification settings, so this is safe;
    // lint cannot see through that helper.
    @SuppressLint("MissingPermission")
    suspend fun update() = updateMutex.withLock {
        val notification = build() ?: run {
            notificationManager.cancel(ID)
            return@withLock
        }
        notificationManager.notify(ID, notification)
    }

    /**
     * Builds the full ongoing notification, or null when the user turned it off
     * or notifications are blocked.
     */
    @SuppressLint("MissingPermission")
    suspend fun build(): Notification? {
        val settings = settingsRepository.settings.first()
        if (!settings.dateNotificationEnabled) return null
        if (!NotificationChannels.canPost(appContext)) return null

        val today = JalaliDate.fromGregorian(LocalDate.now())
        val gregorian = today.toGregorian()
        val hijri = HijriCalendar.fromGregorian(gregorian)

        val todaysEvents = eventsRepository.eventsForDate(today)
        val eventTitle = todaysEvents.firstOrNull { it.rule.isHoliday }?.rule?.title
            ?: todaysEvents.firstOrNull()?.rule?.title

        val planner = plannerRepository.snapshot()
        val tasks = PlannerQueries.tasksOn(planner, gregorian)
        val openTasks = tasks.count { !it.done }
        val pages = PlannerQueries.journalPagesOn(planner, gregorian)
        val anniversaries = PlannerQueries.anniversariesOn(planner, gregorian)
        val workedMinutes = PlannerQueries.workedMinutesOn(planner, gregorian, System.currentTimeMillis())

        val shamsi = DateFormatters.jalaliWithWeekday(today)
        val gregorianLine = appContext.getString(
            R.string.notification_gregorian,
            DateFormatters.gregorian(gregorian),
        )
        val hijriLine = appContext.getString(
            R.string.notification_hijri,
            DateFormatters.hijri(hijri),
        )

        val summary = buildList {
            eventTitle?.let { add(appContext.getString(R.string.notification_event, it)) }
            if (openTasks > 0) {
                add(appContext.getString(R.string.notification_tasks, PersianDigits.toPersian(openTasks)))
            } else if (tasks.isNotEmpty()) {
                add(appContext.getString(R.string.notification_tasks_all_done))
            }
            if (workedMinutes > 0) {
                add(appContext.getString(R.string.notification_worked, PersianDigits.toPersian(workedMinutes)))
            }
            if (pages.isNotEmpty()) {
                add(appContext.getString(R.string.notification_journal, PersianDigits.toPersian(pages.size)))
            }
            anniversaries.forEach { add(appContext.getString(R.string.notification_anniversary, it.title)) }
        }.joinToString("  ·  ")

        // The notification shade follows the system dark mode, not the app's
        // theme setting, so pick text colors from the system configuration.
        val night = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val titleColor = Color.parseColor(if (night) "#FFB9AEFF" else "#FF4B3FD6")
        val textColor = Color.parseColor(if (night) "#FFEAE6F5" else "#FF26243A")
        val mutedColor = Color.parseColor(if (night) "#FFC6C0DA" else "#FF5F5A78")

        val iconBackground = if (night) Color.WHITE else Color.parseColor("#FF26243A")
        val iconForeground = if (night) Color.BLACK else Color.WHITE
        val collapsed = RemoteViews(appContext.packageName, R.layout.notification_date_collapsed).apply {
            setTextViewText(R.id.notification_date_title, shamsi)
            setTextColor(R.id.notification_date_title, textColor)
            setImageViewBitmap(
                R.id.notification_date_icon,
                DayNumberIcon.createFilled(appContext, today.day, 52f, iconBackground, iconForeground),
            )
        }
        val expanded = RemoteViews(appContext.packageName, R.layout.notification_date_expanded).apply {
            setImageViewBitmap(
                R.id.notification_date_icon,
                DayNumberIcon.createFilled(appContext, today.day, 60f, iconBackground, iconForeground),
            )
            setTextViewText(R.id.notification_date_big, shamsi)
            setTextColor(R.id.notification_date_big, titleColor)
            setTextViewText(R.id.notification_date_gregorian, gregorianLine)
            setTextColor(R.id.notification_date_gregorian, textColor)
            setTextViewText(R.id.notification_date_hijri, hijriLine)
            setTextColor(R.id.notification_date_hijri, textColor)
            if (summary.isNotEmpty()) {
                setTextViewText(R.id.notification_date_extra, summary)
                setTextColor(R.id.notification_date_extra, mutedColor)
                setViewVisibility(R.id.notification_date_extra, View.VISIBLE)
            } else {
                setViewVisibility(R.id.notification_date_extra, View.GONE)
            }
        }

        val icon = IconCompat.createWithBitmap(DayNumberIcon.create(appContext, today.day))
        return NotificationCompat.Builder(appContext, NotificationChannels.DATE)
            .setSmallIcon(icon)
            .setContentTitle(shamsi)
            .setContentText(gregorianLine)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            // A fresh `when` bumps the system ranking timestamp on every update so
            // the card stays at the top of the shade (Android ranks by priority,
            // then most-recent ranking time). It differs from the builder's
            // creation time so Android treats it as app-provided, and is hidden.
            .setWhen(rankingStamp())
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setSortKey("0")
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(ReminderNotifier.openSummaryIntent(appContext, gregorian, ID))
            .setDeleteIntent(restoreIntent(appContext))
            .build()
            .apply {
                // FLAG_NO_CLEAR keeps "Clear all" from removing the card; on
                // Android 13+ / 14+ a foreground notification can still be swiped
                // away, and the delete intent immediately posts it again.
                flags = flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT
            }
    }

    /**
     * A minimal notification used the instant the foreground service starts,
     * before the asynchronous full build completes.
     */
    fun placeholder(): Notification {
        val today = JalaliDate.fromGregorian(LocalDate.now())
        val shamsi = DateFormatters.jalaliWithWeekday(today)
        return NotificationCompat.Builder(appContext, NotificationChannels.DATE)
            .setSmallIcon(IconCompat.createWithBitmap(DayNumberIcon.create(appContext, today.day)))
            .setContentTitle(shamsi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setWhen(rankingStamp())
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setSortKey("0")
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(ReminderNotifier.openSummaryIntent(appContext, today.toGregorian(), ID))
            .setDeleteIntent(restoreIntent(appContext))
            .build()
            .apply {
                flags = flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT
            }
    }

    fun cancel() = notificationManager.cancel(ID)

    /**
     * Ranking timestamp for the card. Slightly in the past (never in the future,
     * which Android rejects for ranking) and different from the builder's
     * creation time, so Android's "sort by time" mode honours it and bumps the
     * card to the top.
     */
    private fun rankingStamp(): Long = System.currentTimeMillis() - 50L

    private fun restoreIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            ID,
            Intent(context, DateNotificationRestoreReceiver::class.java).apply {
                action = ACTION_RESTORE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val ID = 1001

        /** Fired when the persistent date card is dismissed (swiped away). */
        const val ACTION_RESTORE = "ir.azar.action.RESTORE_DATE_NOTIFICATION"

        /** Serialises concurrent updates from the service, receivers and app. */
        private val updateMutex = Mutex()
    }
}
