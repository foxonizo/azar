package ir.timeir.reminder

import android.content.Context
import ir.timeir.data.HealthRepository
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.health.CycleCalculator
import ir.timeir.domain.planner.AnniversaryDates
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.domain.planner.ReminderRule
import ir.timeir.notification.ReminderNotifier
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/**
 * Turns a fired reminder alarm (or a "done" tap) into notification and storage
 * changes. Kept separate from [ReminderReceiver] so it can be unit-tested
 * without going through a broadcast.
 */
class ReminderDelivery(
    context: Context,
    private val plannerRepository: PlannerRepository,
    private val settingsRepository: SettingsRepository,
    private val healthRepository: HealthRepository,
) {
    private val appContext = context.applicationContext

    /**
     * Posts the reminder notification when the item still exists and is still
     * eligible. Returns true when a notification was posted.
     */
    suspend fun deliver(kind: ReminderKind, itemId: String, date: LocalDate): Boolean {
        val data = plannerRepository.snapshot()
        return when (kind) {
            ReminderKind.TASK -> {
                val task = data.tasks.firstOrNull { it.id == itemId } ?: return false
                val time = task.time ?: return false
                if (task.done || !task.reminder) return false
                ReminderNotifier.notifyTask(appContext, task, reminderInstant(task.date, time))
                true
            }

            ReminderKind.ANNIVERSARY -> {
                val anniversary = data.anniversaries.firstOrNull { it.id == itemId } ?: return false
                if (!anniversary.reminder) return false
                if (!AnniversaryDates.occursOn(anniversary, date)) return false
                val years = AnniversaryDates.yearsSince(anniversary, date)
                ReminderNotifier.notifyAnniversary(appContext, anniversary, date, years)
                true
            }

            ReminderKind.WORK_LOG -> {
                if (!settingsRepository.settings.first().workLogReminderEnabled) return false
                if (!ReminderRule.isWorkDay(date)) return false
                val workTasks = PlannerQueries.workTasksOn(data, date)
                // Nothing planned means nothing to nag about; planned work with
                // zero logged minutes is exactly the case the reminder exists for.
                if (workTasks.isEmpty()) return false
                val worked = PlannerQueries.workedMinutesOn(data, date, System.currentTimeMillis())
                if (worked > 0) return false
                ReminderNotifier.notifyNoWork(appContext, date)
                true
            }

            ReminderKind.PERIOD, ReminderKind.PMS, ReminderKind.FERTILITY -> deliverHealth(kind, date)
        }
    }

    /**
     * Validates a cycle reminder before posting it: the feature and that kind's
     * switch must still be on, the alarm must fire on the day it was scheduled
     * for, and the predictions must still place a reminder of this kind on
     * [date] (logging a new period re-anchors the predictions, so an old alarm
     * that slips through rescheduling is rejected here).
     */
    private suspend fun deliverHealth(kind: ReminderKind, date: LocalDate): Boolean {
        val settings = settingsRepository.settings.first()
        if (!settings.womenHealthEnabled) return false
        val enabled = when (kind) {
            ReminderKind.PERIOD -> settings.periodReminderEnabled
            ReminderKind.PMS -> settings.pmsReminderEnabled
            ReminderKind.FERTILITY -> settings.fertilityReminderEnabled
            else -> false
        }
        if (!enabled) return false
        if (date != LocalDate.now(ZoneId.systemDefault())) return false
        val health = healthRepository.snapshot()
        if (!CycleCalculator.isReminderDay(health, kind, date)) return false
        ReminderNotifier.notifyHealth(appContext, kind)
        return true
    }

    /** Marks a task done from the notification action and dismisses its notification. */
    suspend fun markTaskDone(taskId: String) {
        plannerRepository.setTaskDone(taskId, true)
        ReminderNotifier.cancel(appContext, ReminderNotifier.taskNotificationId(taskId))
    }

    private fun reminderInstant(date: LocalDate, time: java.time.LocalTime): Long =
        java.time.ZonedDateTime.of(date, time, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
}
