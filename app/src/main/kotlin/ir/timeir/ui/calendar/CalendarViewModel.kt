package ir.timeir.ui.calendar

import androidx.lifecycle.ViewModel
import ir.timeir.data.EventsRepository
import ir.timeir.di.AppContainer
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.event.EventOccurrence
import java.time.LocalDate

/**
 * Calendar data provider. The month is driven by the pager in the UI (so it
 * survives swiping), while this ViewModel supplies "today" and event lookups.
 */
class CalendarViewModel(container: AppContainer) : ViewModel() {

    private val eventsRepository: EventsRepository = container.eventsRepository

    val today: JalaliDate = JalaliDate.fromGregorian(LocalDate.now())

    fun eventsForMonth(year: Int, month: Int): Map<Int, List<EventOccurrence>> =
        eventsRepository.eventsForMonth(year, month)

    fun eventsForDate(date: JalaliDate): List<EventOccurrence> = eventsRepository.eventsForDate(date)
}
