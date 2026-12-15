package ir.timeir.ui.calendar

import androidx.lifecycle.ViewModel
import ir.timeir.data.EventsRepository
import ir.timeir.di.AppContainer
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.event.EventOccurrence

/**
 * Calendar data provider. The visible month is driven by the pager in the UI
 * (so it survives swiping) and the planner data comes from [PlannerViewModel];
 * this ViewModel only resolves the official events of a month or day.
 */
class CalendarViewModel(container: AppContainer) : ViewModel() {

    private val eventsRepository: EventsRepository = container.eventsRepository

    fun eventsForMonth(year: Int, month: Int): Map<Int, List<EventOccurrence>> =
        eventsRepository.eventsForMonth(year, month)

    fun eventsForDate(date: JalaliDate): List<EventOccurrence> = eventsRepository.eventsForDate(date)
}
