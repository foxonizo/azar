package ir.timeir.notification

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import ir.timeir.R
import ir.timeir.data.EventsRepository
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.PlannerQueries
import kotlinx.coroutines.flow.first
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
    suspend fun update() {
        val notification = build() ?: run {
            notificationManager.cancel(ID)
            return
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
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(ReminderNotifier.openSummaryIntent(appContext, gregorian, ID))
            .build()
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
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(ReminderNotifier.openSummaryIntent(appContext, today.toGregorian(), ID))
            .build()
    }

    fun cancel() = notificationManager.cancel(ID)

    companion object {
        const val ID = 1001
    }
}
