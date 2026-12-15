package ir.timeir.domain.planner

import java.time.LocalDate

/** Read-only lookups over [PlannerData] used by the calendar, boards and widgets. */
object PlannerQueries {

    /** Open tasks first, then by time, then by creation order. */
    val taskOrder: Comparator<TaskItem> = compareBy<TaskItem> { it.done }
        .thenBy { it.time == null }
        .thenBy { it.time }
        .thenBy { it.createdAt }

    /** Tasks of one day in display order. */
    fun tasksOn(data: PlannerData, date: LocalDate): List<TaskItem> =
        data.tasks.filter { it.date == date }.sortedWith(taskOrder)

    /** Memories of one day, newest first, plus any without photos last. */
    fun memoriesOn(data: PlannerData, date: LocalDate): List<MemoryItem> =
        data.memories.filter { it.date == date }.sortedByDescending { it.createdAt }

    /** Anniversaries that fall on [date] (see [AnniversaryDates.occursOn]). */
    fun anniversariesOn(data: PlannerData, date: LocalDate): List<Anniversary> =
        data.anniversaries.filter { AnniversaryDates.occursOn(it, date) }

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

    /** All memories grouped by day, newest day first and newest first within a day. */
    fun memoriesByDay(data: PlannerData): List<Pair<LocalDate, List<MemoryItem>>> =
        data.memories.groupBy { it.date }.entries
            .sortedByDescending { it.key }
            .map { (date, items) -> date to items.sortedByDescending { it.createdAt } }

    /** Anniversaries paired with their next occurrence on or after [from], soonest first. */
    fun anniversariesByNext(data: PlannerData, from: LocalDate): List<Pair<Anniversary, LocalDate>> =
        data.anniversaries
            .map { it to AnniversaryDates.nextOccurrence(it, from) }
            .sortedWith(compareBy({ it.second }, { it.first.createdAt }, { it.first.title }))

    /** Whole days from [from] until [date]; 0 means today, 1 tomorrow. */
    fun daysUntil(from: LocalDate, date: LocalDate): Long =
        java.time.temporal.ChronoUnit.DAYS.between(from, date)
}
