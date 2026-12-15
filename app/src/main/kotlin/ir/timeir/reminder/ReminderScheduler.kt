package ir.timeir.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ir.timeir.data.HealthRepository
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.health.CycleCalculator
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.domain.planner.ReminderRule
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Arms the platform alarm manager with every upcoming task and anniversary
 * reminder, plus a daily "midnight" alarm that refreshes the date notification
 * and widgets when the day changes.
 *
 * The exact reminder PendingIntents that are currently armed are remembered in
 * private SharedPreferences so a reschedule can cancel the ones that no longer
 * exist (deleted tasks, disabled reminders) as well as re-arm the rest.
 */
class ReminderScheduler(
    context: Context,
    private val plannerRepository: PlannerRepository,
    private val settingsRepository: SettingsRepository,
    private val healthRepository: HealthRepository,
) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Cancels everything previously armed and schedules the current pending
     * reminders and the next midnight refresh. Safe to call from the app,
     * receivers and after every planner/settings change.
     */
    suspend fun rescheduleAll() {
        cancelPreviouslyScheduled()
        val data = plannerRepository.snapshot()
        val zone = ZoneId.systemDefault()
        val settings = settingsRepository.settings.first()
        val now = Instant.now()
        val pending = ReminderRule.pendingReminders(data, now, zone, settings.workLogReminderEnabled).toMutableList()
        if (settings.womenHealthEnabled) {
            // Cycle reminders are only armed while the women's health feature is
            // on; disabling it or a single reminder kind cancels its alarm too.
            pending += CycleCalculator.upcomingReminders(
                data = healthRepository.snapshot(),
                now = now,
                zone = zone,
                periodReminder = settings.periodReminderEnabled,
                pmsReminder = settings.pmsReminderEnabled,
                fertilityReminder = settings.fertilityReminderEnabled,
            )
        }

        val armedCodes = HashSet<String>()
        for (reminder in pending) {
            val code = requestCode(reminder.kind, reminder.itemId)
            // Two ids hashing to the same code would overwrite each other; the
            // first (earliest) reminder keeps the slot.
            if (!armedCodes.add(code.toString())) continue
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                action = ACTION_REMINDER
                putExtra(EXTRA_KIND, reminder.kind.name)
                putExtra(EXTRA_ITEM_ID, reminder.itemId)
                putExtra(EXTRA_DATE, reminder.date.toString())
            }
            val pi = PendingIntent.getBroadcast(
                appContext,
                code,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setAlarm(reminder.triggerAt, pi)
        }
        scheduleMidnight(zone)
        prefs.edit().putStringSet(KEY_CODES, armedCodes).apply()
    }

    /** Cancels all armed reminder alarms (not the midnight refresh). */
    fun cancelReminders() {
        cancelPreviouslyScheduled()
    }

    private fun scheduleMidnight(zone: ZoneId) {
        val now = ZonedDateTime.now(zone)
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val intent = Intent(appContext, MaintenanceReceiver::class.java).apply {
            action = ACTION_MIDNIGHT
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(nextMidnight, pi)
    }

    private fun setAlarm(triggerAt: Long, operation: PendingIntent) {
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        } else {
            // Exact-alarm access not granted: fall back to an inexact alarm that
            // the system may delay slightly.
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }
    }

    private fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun cancelPreviouslyScheduled() {
        val codes = prefs.getStringSet(KEY_CODES, emptySet()).orEmpty().toList()
        if (codes.isEmpty()) return
        val bareIntent = Intent(appContext, ReminderReceiver::class.java).setAction(ACTION_REMINDER)
        for (code in codes) {
            val requestCode = code.toIntOrNull() ?: continue
            val pi = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                bareIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) alarmManager.cancel(pi)
        }
        prefs.edit().remove(KEY_CODES).apply()
    }

    companion object {
        private const val PREFS = "reminder_alarms"
        private const val KEY_CODES = "armed_codes"

        const val ACTION_REMINDER = "ir.timeir.action.REMINDER"
        const val ACTION_MIDNIGHT = "ir.timeir.action.MIDNIGHT"

        /**
         * Sent by the system (API 31+) when the user grants or revokes
         * "Alarms & reminders" access, so alarms are re-created as exact or inexact.
         */
        const val ACTION_EXACT_ALARM_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_DATE = "extra_date"

        const val MIDNIGHT_REQUEST_CODE = 1000

        /** Request code of the alarm for a planner item. Never collides with midnight. */
        fun requestCode(kind: ReminderKind, itemId: String): Int {
            val hash = (kind.ordinal * 1_000_003) xor itemId.hashCode()
            return 1001 + (hash and 0x1FFF_FFFF)
        }
    }
}

/** Parses the ISO date carried by a reminder alarm intent. */
internal fun parseReminderDate(raw: String?): LocalDate? =
    raw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
