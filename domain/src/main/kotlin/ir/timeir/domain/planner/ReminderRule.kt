package ir.timeir.domain.planner

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** What a scheduled reminder refers to. */
enum class ReminderKind { TASK, ANNIVERSARY }

/**
 * A reminder that should be armed with the platform alarm manager.
 *
 * @property kind Whether the reminder belongs to a task or an anniversary.
 * @property itemId Id of the [TaskItem] or [Anniversary].
 * @property title Title shown in the notification.
 * @property triggerAt When the alarm should fire, in epoch milliseconds.
 * @property date The calendar day the reminder belongs to (used by the UI to open that day).
 */
data class PendingReminder(
    val kind: ReminderKind,
    val itemId: String,
    val title: String,
    val triggerAt: Long,
    val date: LocalDate,
)

/**
 * Decides which reminders should be scheduled. Pure functions over the planner
 * data and a clock/zone so the behaviour is unit-testable without Android.
 */
object ReminderRule {

    /** Time of day at which anniversary reminders fire. */
    const val ANNIVERSARY_HOUR = 9
    const val ANNIVERSARY_MINUTE = 0

    /**
     * The reminder instant of a task in [zone], or null when the task has no
     * reminder, is already done, or has no time of day.
     */
    fun taskReminderAt(task: TaskItem, zone: ZoneId): Long? {
        if (!task.reminder || task.done) return null
        val time = task.time ?: return null
        return ZonedDateTime.of(task.date, time, zone).toInstant().toEpochMilli()
    }

    /**
     * All reminders strictly after [now]: every open task with a reminder in
     * the future, plus the next occurrence of every anniversary with a
     * reminder (today at 09:00, or the next year if that has already passed).
     * Sorted by trigger time.
     */
    fun pendingReminders(data: PlannerData, now: Instant, zone: ZoneId): List<PendingReminder> {
        val nowMillis = now.toEpochMilli()
        val today = now.atZone(zone).toLocalDate()
        val result = ArrayList<PendingReminder>()

        for (task in data.tasks) {
            val at = taskReminderAt(task, zone) ?: continue
            if (at > nowMillis) {
                result += PendingReminder(ReminderKind.TASK, task.id, task.title, at, task.date)
            }
        }

        for (anniversary in data.anniversaries) {
            if (!anniversary.reminder) continue
            var occurrence = AnniversaryDates.nextOccurrence(anniversary, today)
            var trigger = ZonedDateTime.of(
                occurrence,
                LocalTime.of(ANNIVERSARY_HOUR, ANNIVERSARY_MINUTE),
                zone,
            ).toInstant().toEpochMilli()
            if (trigger <= nowMillis) {
                occurrence = AnniversaryDates.nextOccurrence(anniversary, occurrence.plusDays(1))
                trigger = ZonedDateTime.of(
                    occurrence,
                    LocalTime.of(ANNIVERSARY_HOUR, ANNIVERSARY_MINUTE),
                    zone,
                ).toInstant().toEpochMilli()
            }
            result += PendingReminder(ReminderKind.ANNIVERSARY, anniversary.id, anniversary.title, trigger, occurrence)
        }

        return result.sortedWith(compareBy({ it.triggerAt }, { it.kind.ordinal }, { it.itemId }))
    }

    /**
     * The anniversary dates in the Jalali month [year]/[month] that should be
     * marked, given [anniversaries]. Useful for month grids.
     */
    fun anniversaryDaysInMonth(
        anniversaries: List<Anniversary>,
        year: Int,
        month: Int,
    ): Set<Int> = anniversaries
        .filter { it.month == month }
        .map { AnniversaryDates.occurrenceInYear(it, year).let { d -> ir.timeir.domain.calendar.JalaliDate.fromGregorian(d).day } }
        .toSet()
}
