package ir.timeir.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import ir.timeir.MainActivity
import ir.timeir.R
import ir.timeir.data.AppSettings
import ir.timeir.data.CitiesRepository
import ir.timeir.data.EventsRepository
import ir.timeir.data.PrayerTimesProvider
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.prayer.PrayerSchedule
import ir.timeir.domain.prayer.PrayerType
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * The persistent, foreground-free ongoing notification that shows today's
 * Jalali date (with a dynamically-drawn day-number icon), the Gregorian and
 * Hijri dates, today's event if any, and the next prayer time.
 */
class DateNotification(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val eventsRepository: EventsRepository,
    private val citiesRepository: CitiesRepository,
    private val prayerProvider: PrayerTimesProvider,
) {
    private val notificationManager = NotificationManagerCompat.from(context)

    suspend fun update() {
        val settings = settingsRepository.settings.first()
        if (!settings.dateNotificationEnabled) {
            notificationManager.cancel(ID)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val today = JalaliDate.fromGregorian(LocalDate.now())
        val gregorian = today.toGregorian()
        val hijri = HijriCalendar.fromGregorian(gregorian)

        val todaysEvents = eventsRepository.eventsForDate(today)
        val eventTitle = todaysEvents.firstOrNull { it.rule.isHoliday }?.rule?.title
            ?: todaysEvents.firstOrNull()?.rule?.title

        val body = buildString {
            append(DateFormatters.gregorian(gregorian))
            append("  ·  ")
            append(DateFormatters.hijri(hijri))
            if (eventTitle != null) {
                append('\n')
                append(eventTitle)
            }
            nextPrayerText(settings)?.let {
                append('\n')
                append(it)
            }
        }

        val icon = IconCompat.createWithBitmap(DayNumberIcon.create(context, today.day))
        val notification = NotificationCompat.Builder(context, NotificationChannels.DATE)
            .setSmallIcon(icon.toIcon())
            .setContentTitle(DateFormatters.jalaliWithWeekday(today))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        notificationManager.notify(ID, notification)
    }

    fun cancel() = notificationManager.cancel(ID)

    private suspend fun nextPrayerText(settings: AppSettings): String? {
        val city = citiesRepository.findById(settings.cityId) ?: return null
        val parameters = prayerProvider.parameters(settings)
        val (today, tomorrow) = prayerProvider.todayAndTomorrow(city, parameters)
        val now = ZonedDateTime.now(city.timezone)
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, PrayerType.entries.toSet())
            ?: return null
        return context.getString(
            R.string.next_prayer_notification,
            next.type.persianName,
            DateFormatters.time(next.time.hour, next.time.minute),
        )
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ID = 1001
    }
}
