package ir.timeir.widget

import android.content.Context
import ir.timeir.AzarApp
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.PlannerQueries
import ir.timeir.domain.planner.TaskItem
import java.time.LocalDate

/** Shared data providers used by the Glance widgets. */
object WidgetData {

    data class Today(
        val jalali: JalaliDate,
        val gregorian: LocalDate,
        val hijriYear: Int,
        val hijriMonth: Int,
        val hijriDay: Int,
    )

    /** What today looks like in the planner. */
    data class TodayPlan(
        val tasks: List<TaskItem>,
        val openTasks: Int,
        val journalPages: Int,
        val anniversaries: List<String>,
    )

    suspend fun today(): Today {
        val jalali = JalaliDate.fromGregorian(LocalDate.now())
        val hijri = HijriCalendar.fromGregorian(jalali.toGregorian())
        return Today(jalali, jalali.toGregorian(), hijri.year, hijri.month, hijri.day)
    }

    suspend fun todayPlan(context: Context): TodayPlan {
        val container = (context.applicationContext as AzarApp).container
        val data = container.plannerRepository.snapshot()
        val today = LocalDate.now()
        val tasks = PlannerQueries.tasksOn(data, today)
        return TodayPlan(
            tasks = tasks,
            openTasks = tasks.count { !it.done },
            journalPages = PlannerQueries.journalPagesOn(data, today).size,
            anniversaries = PlannerQueries.anniversariesOn(data, today).map { it.title },
        )
    }

    /** Today's official events and anniversaries, shown beside the cute calendar widget. */
    data class Occasions(
        val events: List<String> = emptyList(),
        val anniversaries: List<String> = emptyList(),
    )

    suspend fun todayOccasions(context: Context): Occasions {
        val container = (context.applicationContext as AzarApp).container
        val today = JalaliDate.fromGregorian(LocalDate.now())
        val events = runCatching {
            container.eventsRepository.eventsForDate(today).map { it.rule.title }.distinct()
        }.getOrDefault(emptyList())
        val planner = container.plannerRepository.snapshot()
        val anniversaries = PlannerQueries.anniversariesOn(planner, today.toGregorian()).map { it.title }
        return Occasions(events = events, anniversaries = anniversaries)
    }

    suspend fun monthGrid(year: Int, month: Int): MonthGrid {
        val firstDay = JalaliDate(year, month, 1)
        val daysInMonth = firstDay.monthLength
        // Saturday-first index of the first day of the month (0..6).
        val leadingBlanks = firstDay.weekday.ordinal
        return MonthGrid(year, month, leadingBlanks, daysInMonth)
    }

    /** Day-of-month sets per kind that should show a dot in the month widget. */
    data class MonthMarkers(
        val taskDays: Set<Int> = emptySet(),
        val journalDays: Set<Int> = emptySet(),
        val anniversaryDays: Set<Int> = emptySet(),
    )

    suspend fun monthMarkers(context: Context, year: Int, month: Int): MonthMarkers {
        val container = (context.applicationContext as AzarApp).container
        return markers(container.plannerRepository.snapshot(), year, month)
    }

    /** Pure marker computation, unit-testable without Android. */
    fun markers(data: PlannerData, year: Int, month: Int): MonthMarkers {
        fun dayInMonth(date: LocalDate): Int? {
            val j = JalaliDate.fromGregorian(date)
            return if (j.year == year && j.month == month) j.day else null
        }
        val anniversaryDays = data.anniversaries
            .mapNotNull { anniversary ->
                ir.timeir.domain.planner.AnniversaryDates.occurrenceInMonth(anniversary, year, month)
                    ?.let { date -> JalaliDate.fromGregorian(date).day }
            }
            .toSet()
        return MonthMarkers(
            taskDays = data.tasks.mapNotNull { dayInMonth(it.date) }.toSet(),
            journalDays = data.journal.filter { it.trashedAt == null }.mapNotNull { dayInMonth(it.date) }.toSet(),
            anniversaryDays = anniversaryDays,
        )
    }
}

data class MonthGrid(
    val year: Int,
    val month: Int,
    val leadingBlanks: Int,
    val daysInMonth: Int,
)
