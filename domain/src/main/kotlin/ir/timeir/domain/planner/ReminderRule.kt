package ir.timeir.domain.planner

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** What a scheduled reminder refers to. */
enum class ReminderKind { TASK, ANNIVERSARY, WORK_LOG, PERIOD, PMS, FERTILITY }

/**
 * A reminder that should be armed with the platform alarm manager.
 *
 * @property kind Whether the reminder belongs to a task, an anniversary or the
 *   daily work-log nudge.
 * @property itemId Id of the [TaskItem] or [Anniversary]; `work-log` for the
 *   daily work reminder.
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

    /** Time of day at which the "no work logged today" nudge fires. */
    const val WORK_LOG_HOUR = 20
    const val WORK_LOG_MINUTE = 0

    /** Stable item id used by the daily work-log reminder. */
    const val WORK_LOG_ITEM_ID = "work-log"

    /** Iranian weekend: no work-log nudge on Thursday and Friday. */
    fun isWorkDay(date: LocalDate): Boolean =
        date.dayOfWeek != DayOfWeek.THURSDAY && date.dayOfWeek != DayOfWeek.FRIDAY

    /**
     * The reminder instant of a task in [zone], or null when the task has no
     * reminder, is already done, or has no time of day.
     */
    fun taskReminderAt(task: TaskItem, zone: ZoneId): Long? {
        if ((!task.reminder && !task.alarm) || task.done) return null
        val time = task.time ?: return null
        return ZonedDateTime.of(task.date, time, zone).toInstant().toEpochMilli()
    }

    /** The work-log nudge instant for [date], or null on Thursday/Friday. */
    fun workLogReminderAt(date: LocalDate, zone: ZoneId): Long? {
        if (!isWorkDay(date)) return null
        return ZonedDateTime.of(
            date,
            LocalTime.of(WORK_LOG_HOUR, WORK_LOG_MINUTE),
            zone,
        ).toInstant().toEpochMilli()
    }

    /** The next work-log nudge strictly after [now], or null within a week. */
    fun nextWorkLogReminder(now: Instant, zone: ZoneId): PendingReminder? {
        val today = now.atZone(zone).toLocalDate()
        val nowMillis = now.toEpochMilli()
        for (offset in 0L..7L) {
            val date = today.plusDays(offset)
            val at = workLogReminderAt(date, zone) ?: continue
            if (at > nowMillis) {
                return PendingReminder(ReminderKind.WORK_LOG, WORK_LOG_ITEM_ID, "", at, date)
            }
        }
        return null
    }

    /**
     * All reminders strictly after [now]: every open task with a reminder in
     * the future, the next occurrence of every anniversary with a reminder
     * (today at 09:00, or the next year if that has already passed), and the
     * daily work-log nudge when [workLogReminder] is enabled. Sorted by time.
     */
    fun pendingReminders(
        data: PlannerData,
        now: Instant,
        zone: ZoneId,
        workLogReminder: Boolean = false,
    ): List<PendingReminder> {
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
            if (!anniversary.reminder && !anniversary.alarm) continue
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

        if (workLogReminder) {
            nextWorkLogReminder(now, zone)?.let { result += it }
        }

        return result.sortedWith(compareBy({ it.triggerAt }, { it.kind.ordinal }, { it.itemId }))
    }

    /**
     * The anniversary dates in the Jalali month [year]/[month] that should be
     * marked, given [anniversaries] (both yearly and monthly, with day clamping).
     * Useful for month grids.
     */
    fun anniversaryDaysInMonth(
        anniversaries: List<Anniversary>,
        year: Int,
        month: Int,
    ): Set<Int> = anniversaries.mapNotNull { anniversary ->
        AnniversaryDates.occurrenceInMonth(anniversary, year, month)
            ?.let { d -> ir.timeir.domain.calendar.JalaliDate.fromGregorian(d).day }
    }.toSet()
}

/** Whole minutes between two epoch-millisecond instants, rounded down. */
fun minutesBetween(fromMillis: Long, toMillis: Long): Int =
    (ChronoUnit.MILLIS.between(Instant.ofEpochMilli(fromMillis), Instant.ofEpochMilli(toMillis)) / 60_000L)
        .coerceAtLeast(0L)
        .coerceAtMost(TaskItem.MAX_SESSION_MINUTES.toLong())
        .toInt()
