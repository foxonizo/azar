package ir.timeir.reminder

import android.content.Context
import ir.timeir.data.HealthRepository
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.health.CycleCalculator
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.planner.AnniversaryDates
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.domain.planner.ReminderRule
import ir.timeir.notification.AlarmPlayer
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
                val notify = task.reminder
                val ring = task.alarm
                if (task.done || (!notify && !ring)) return false
                if (ring) {
                    val settings = settingsRepository.settings.first()
                    AlarmPlayer.play(appContext, settings.alarmSoundUri, volume = settings.alarmVolume)
                }
                ReminderNotifier.notifyTask(
                    appContext,
                    task,
                    reminderInstant(task.date, time),
                    notify = notify,
                    ring = ring,
                )
                true
            }

            ReminderKind.ANNIVERSARY -> {
                val anniversary = data.anniversaries.firstOrNull { it.id == itemId } ?: return false
                val notify = anniversary.reminder
                val ring = anniversary.alarm
                if (!notify && !ring) return false
                if (!AnniversaryDates.occursOn(anniversary, date)) return false
                val monthly = anniversary.recurrence == ir.timeir.domain.planner.AnniversaryRecurrence.MONTHLY
                val count = if (monthly) {
                    AnniversaryDates.monthsSince(anniversary, date)
                } else {
                    AnniversaryDates.yearsSince(anniversary, date)
                }
                if (ring) {
                    val settings = settingsRepository.settings.first()
                    AlarmPlayer.play(appContext, settings.alarmSoundUri, volume = settings.alarmVolume)
                }
                ReminderNotifier.notifyAnniversary(
                    appContext,
                    anniversary,
                    date,
                    count,
                    notify = notify,
                    ring = ring,
                )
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

            ReminderKind.PERIOD -> deliverPeriodCheck(date)
            ReminderKind.PMS, ReminderKind.FERTILITY -> deliverHealth(kind, date)
        }
    }

    /**
     * Posts the "did your period start?" check-in of [date]. Only on the day
     * itself, while the feature and the period reminder are on, and while the
     * date is one of the current prediction's check-in days that has not
     * already been answered "No" or re-anchored by a new logged period.
     */
    private suspend fun deliverPeriodCheck(date: LocalDate): Boolean {
        val settings = settingsRepository.settings.first()
        if (!settings.womenHealthEnabled || !settings.periodReminderEnabled) return false
        if (date != LocalDate.now(ZoneId.systemDefault())) return false
        val health = healthRepository.snapshot()
        val checkIn = CycleCalculator.periodCheckInOn(health, date) ?: return false
        ReminderNotifier.notifyPeriodCheck(appContext, date, checkIn.dayIndex)
        return true
    }

    /**
     * Validates a continuous cycle reminder (PMS or fertile window) before
     * posting it: the feature and that kind's switch must still be on, the
     * alarm must fire on the day it was scheduled for, and the predictions
     * must still place a reminder of this kind on [date].
     */
    private suspend fun deliverHealth(kind: ReminderKind, date: LocalDate): Boolean {
        val settings = settingsRepository.settings.first()
        if (!settings.womenHealthEnabled) return false
        val enabled = when (kind) {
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

    /**
     * Handles the «بله» / «نه» action of the period check-in of [date].
     *
     * - Yes: logs the period as starting on [date] (flow «متوسط»), which
     *   re-anchors the cycle and all following predictions to that day.
     * - No: records the decline so the day is not asked again. When it was the
     *   third and last check-in day, a gentle care notification is posted
     *   telling the user to check on herself if she does not feel well.
     *
     * Returns false when the response is not valid for the current data (e.g.
     * feature off, the date is outside the 3 check-in days, or already
     * declined).
     */
    suspend fun respondToPeriodCheck(date: LocalDate, started: Boolean): Boolean {
        val settings = settingsRepository.settings.first()
        if (!settings.womenHealthEnabled) return false
        val data = healthRepository.snapshot()
        val checkIn = CycleCalculator.periodCheckInOn(data, date, ignoreDeclines = started) ?: return false
        ReminderNotifier.cancel(appContext, ReminderNotifier.PERIOD_NOTIFICATION_ID)
        if (started) {
            val existing = data.logOn(date)
            val log = when {
                existing == null -> HealthLog(date = date, flow = FlowLevel.MEDIUM)
                existing.isPeriodDay -> existing
                else -> existing.copy(flow = FlowLevel.MEDIUM)
            }
            healthRepository.saveLog(log)
            return true
        }
        if (data.hasDeclinedPeriodCheck(date)) return false
        healthRepository.declinePeriodCheck(date)
        if (checkIn.dayIndex == CycleCalculator.PERIOD_CHECK_DAYS - 1) {
            ReminderNotifier.notifyPeriodCare(appContext)
        }
        return true
    }

    /** Marks a task done from the notification action and dismisses its notification. */
    suspend fun markTaskDone(taskId: String) {
        AlarmPlayer.stop()
        plannerRepository.setTaskDone(taskId, true)
        ReminderNotifier.cancel(appContext, ReminderNotifier.taskNotificationId(taskId))
    }

    private fun reminderInstant(date: LocalDate, time: java.time.LocalTime): Long =
        java.time.ZonedDateTime.of(date, time, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
}
