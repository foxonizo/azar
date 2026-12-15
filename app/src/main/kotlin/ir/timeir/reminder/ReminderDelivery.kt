package ir.timeir.reminder

import android.content.Context
import ir.timeir.data.PlannerRepository
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.planner.AnniversaryDates
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.notification.ReminderNotifier
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Turns a fired reminder alarm (or a "done" tap) into notification and storage
 * changes. Kept separate from [ReminderReceiver] so it can be unit-tested
 * without going through a broadcast.
 */
class ReminderDelivery(
    context: Context,
    private val plannerRepository: PlannerRepository,
    private val settingsRepository: SettingsRepository,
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
                if (!ir.timeir.domain.planner.ReminderRule.isWorkDay(date)) return false
                val workTasks = PlannerQueries.workTasksOn(data, date)
                // Nothing planned means nothing to nag about; planned work with
                // zero logged minutes is exactly the case the reminder exists for.
                if (workTasks.isEmpty()) return false
                val worked = PlannerQueries.workedMinutesOn(data, date, System.currentTimeMillis())
                if (worked > 0) return false
                ReminderNotifier.notifyNoWork(appContext, date)
                true
            }
        }
    }

    /** Marks a task done from the notification action and dismisses its notification. */
    suspend fun markTaskDone(taskId: String) {
        plannerRepository.setTaskDone(taskId, true)
        ReminderNotifier.cancel(appContext, ReminderNotifier.taskNotificationId(taskId))
    }

    private fun reminderInstant(date: LocalDate, time: java.time.LocalTime): Long =
        java.time.ZonedDateTime.of(date, time, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
}
