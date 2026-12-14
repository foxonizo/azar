package ir.timeir.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ir.timeir.data.CitiesRepository
import ir.timeir.data.PrayerTimesProvider
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.prayer.PrayerSchedule
import ir.timeir.domain.prayer.PrayerType
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime

/**
 * Schedules exact azan alarms via [AlarmManager] for every enabled prayer of
 * today and tomorrow, plus a daily midnight maintenance alarm.
 *
 * Scheduling is idempotent: [rescheduleAll] cancels the previous alarms first,
 * so it is safe to call from app start, on settings/city changes, and from the
 * system maintenance receivers.
 */
class AlarmScheduler(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val citiesRepository: CitiesRepository,
    private val prayerProvider: PrayerTimesProvider,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** Recomputes and schedules all alarms for today and tomorrow. */
    suspend fun rescheduleAll() {
        val settings = settingsRepository.settings.first()
        val city = citiesRepository.findById(settings.cityId) ?: return
        val parameters = prayerProvider.parameters(settings)
        val (today, tomorrow) = prayerProvider.todayAndTomorrow(city, parameters)
        val now = ZonedDateTime.now(city.timezone)

        cancelPrayerAlarms()

        val enabled = settings.prayerSettings.enabled.filterValues { it }.keys intersect PrayerType.AZAN_TYPES
        for (prayer in PrayerSchedule.upcoming(now, today, tomorrow, enabled)) {
            // Today's and tomorrow's alarms must use distinct request codes, or
            // tomorrow's identifier would overwrite today's PendingIntent.
            val dayIndex = if (prayer.time.toLocalDate() == today.date) 0 else 1
            schedulePrayer(
                prayer.type,
                prayer.time.toInstant().toEpochMilli(),
                settings.prayerSettings.soundFor(prayer.type),
                settings.prayerSettings.volumeFor(prayer.type),
                prayerRequestCode(prayer.type, dayIndex),
            )
        }

        scheduleMidnight(now)
    }

    private fun schedulePrayer(
        type: PrayerType,
        epochMillis: Long,
        sound: ir.timeir.data.SoundChoice,
        volumePercent: Int,
        requestCode: Int,
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_FIRED
            putExtra(EXTRA_PRAYER, type.name)
            putExtra(EXTRA_TRIGGER_AT, epochMillis)
            putExtra(EXTRA_SOUND, sound.name)
            putExtra(EXTRA_VOLUME, volumePercent)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, epochMillis, pi)
        } else {
            // Exact-alarm permission not granted: degrade to an inexact alarm.
            alarmManager.set(AlarmManager.RTC_WAKEUP, epochMillis, pi)
        }
    }

    private fun scheduleMidnight(now: ZonedDateTime) {
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val intent = Intent(context, MaintenanceReceiver::class.java).apply {
            action = ACTION_MIDNIGHT
        }
        val pi = PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnight, pi)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, nextMidnight, pi)
        }
    }

    private fun cancelPrayerAlarms() {
        for (type in PrayerType.entries) {
            for (dayIndex in 0..1) {
                // The action is part of the PendingIntent's identity, so it must
                // match the alarm that was actually scheduled.
                val cancelIntent = Intent(context, AlarmReceiver::class.java).apply {
                    action = ACTION_ALARM_FIRED
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    prayerRequestCode(type, dayIndex),
                    cancelIntent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) alarmManager.cancel(pi)
            }
        }
    }

    private fun prayerRequestCode(type: PrayerType, dayIndex: Int): Int =
        type.ordinal + dayIndex * PrayerType.entries.size

    companion object {
        const val ACTION_ALARM_FIRED = "ir.timeir.action.ALARM_FIRED"
        const val ACTION_MIDNIGHT = "ir.timeir.action.MIDNIGHT"

        /**
         * Sent by the system (API 31+) when the user grants or revokes
         * "Alarms & reminders" access. Written as a literal because the
         * framework constant is only available from API 31 while minSdk is 26.
         */
        const val ACTION_EXACT_ALARM_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        const val EXTRA_PRAYER = "extra_prayer"
        const val EXTRA_TRIGGER_AT = "extra_trigger_at"
        const val EXTRA_SOUND = "extra_sound"
        const val EXTRA_VOLUME = "extra_volume"
        const val MIDNIGHT_REQUEST_CODE = 1000
    }
}
