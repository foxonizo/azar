package ir.timeir.domain.planner

import java.time.LocalDate

/** Read-only lookups over [PlannerData] used by the calendar, boards and widgets. */
object PlannerQueries {

    /** Open tasks first, then by time, then by creation order. */
    val taskOrder: Comparator<TaskItem> = compareBy<TaskItem> { it.done }
        .thenBy { it.time == null }
        .thenBy { it.time }
        .thenBy { it.createdAt }

    /** All tasks of one day in display order. */
    fun tasksOn(data: PlannerData, date: LocalDate): List<TaskItem> =
        data.tasks.filter { it.date == date }.sortedWith(taskOrder)

    /** Personal (non-work) tasks of one day. */
    fun personalTasksOn(data: PlannerData, date: LocalDate): List<TaskItem> =
        tasksOn(data, date).filter { !it.work }

    /** Work tasks of one day. */
    fun workTasksOn(data: PlannerData, date: LocalDate): List<TaskItem> =
        tasksOn(data, date).filter { it.work }

    /** Total worked minutes of the work tasks on [date], including running timers. */
    fun workedMinutesOn(data: PlannerData, date: LocalDate, nowMillis: Long): Int =
        data.tasks.filter { it.work && it.date == date }.sumOf { it.workedMinutes(nowMillis) }

    /** Total estimated minutes of the work tasks on [date]. */
    fun estimateMinutesOn(data: PlannerData, date: LocalDate): Int =
        data.tasks.filter { it.work && it.date == date }.sumOf { it.estimateMinutes }

    /** Anniversaries that fall on [date] (see [AnniversaryDates.occursOn]). */
    fun anniversariesOn(data: PlannerData, date: LocalDate): List<Anniversary> =
        data.anniversaries.filter { AnniversaryDates.occursOn(it, date) }

    /** Active journal pages of one day, oldest first (trashed pages excluded). */
    fun journalPagesOn(data: PlannerData, date: LocalDate): List<JournalPage> =
        data.journal.filter { it.date == date && it.trashedAt == null }.sortedBy { it.createdAt }

    /** The whole active journal ordered like a book: by day, then by creation time. */
    fun journalPagesSorted(data: PlannerData): List<JournalPage> =
        data.journal.filter { it.trashedAt == null }
            .sortedWith(compareBy<JournalPage> { it.date }.thenBy { it.createdAt })

    /** Active journal pages grouped by day, newest day first. */
    fun journalByDay(data: PlannerData): List<Pair<LocalDate, List<JournalPage>>> =
        data.journal.filter { it.trashedAt == null }.groupBy { it.date }.entries
            .sortedByDescending { it.key }
            .map { (date, pages) -> date to pages.sortedBy { it.createdAt } }

    /** All active (non-trashed) journal entries for the library screen. */
    fun activeJournal(data: PlannerData): List<JournalPage> =
        data.journal.filter { it.trashedAt == null }

    /** Trashed journal entries waiting in the recycle bin. */
    fun trashedJournal(data: PlannerData): List<JournalPage> =
        data.journal.filter { it.trashedAt != null }.sortedByDescending { it.trashedAt }

    /** Open tasks on or after [from], ordered by date then time. */
    fun upcomingTasks(data: PlannerData, from: LocalDate): List<TaskItem> =
        data.tasks
            .filter { !it.done && !it.date.isBefore(from) }
            .sortedWith(
                compareBy<TaskItem> { it.date }
                    .thenBy { it.time == null }
                    .thenBy { it.time }
                    .thenBy { it.createdAt },
            )

    /**
     * All tasks grouped by day in ascending date order. Within a day the
     * [taskOrder] applies, so finished tasks sink to the bottom.
     */
    fun tasksByDay(data: PlannerData): List<Pair<LocalDate, List<TaskItem>>> =
        data.tasks.groupBy { it.date }.toSortedMap().map { (date, tasks) -> date to tasks.sortedWith(taskOrder) }

    /** Tasks of one kind (work or personal) grouped by day. */
    fun tasksByDay(data: PlannerData, work: Boolean): List<Pair<LocalDate, List<TaskItem>>> =
        data.tasks.filter { it.work == work }
            .groupBy { it.date }
            .toSortedMap()
            .map { (date, tasks) -> date to tasks.sortedWith(taskOrder) }

    /** Anniversaries paired with their next occurrence on or after [from], soonest first. */
    fun anniversariesByNext(data: PlannerData, from: LocalDate): List<Pair<Anniversary, LocalDate>> =
        data.anniversaries
            .map { it to AnniversaryDates.nextOccurrence(it, from) }
            .sortedWith(compareBy({ it.second }, { it.first.createdAt }, { it.first.title }))

    /** Whole days from [from] until [date]; 0 means today, 1 tomorrow. */
    fun daysUntil(from: LocalDate, date: LocalDate): Long =
        java.time.temporal.ChronoUnit.DAYS.between(from, date)
}
