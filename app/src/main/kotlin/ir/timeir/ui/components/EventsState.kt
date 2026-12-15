package ir.timeir.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ir.timeir.di.appContainer
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.event.EventOccurrence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Official events of a month, loaded without blocking the UI thread.
 *
 * The first call returns the cached result when the year is already resolved
 * (instant) or an empty map while the catalog is parsed on the IO dispatcher;
 * the composable then recomposes once with the events. Repeated visits are a
 * plain cache hit inside [ir.timeir.data.EventsRepository].
 */
@Composable
fun rememberMonthEvents(year: Int, month: Int): Map<Int, List<EventOccurrence>> {
    val repository = appContainer().eventsRepository
    var events by remember(year, month) {
        mutableStateOf(repository.cachedMonth(year, month) ?: emptyMap())
    }
    LaunchedEffect(year, month) {
        val cached = repository.cachedMonth(year, month)
        if (cached != null) {
            events = cached
        } else {
            events = withContext(Dispatchers.IO) { repository.eventsForMonth(year, month) }
        }
    }
    return events
}

/** Official events of a day, loaded off the main thread (see [rememberMonthEvents]). */
@Composable
fun rememberDayEvents(date: JalaliDate): List<EventOccurrence> {
    val repository = appContainer().eventsRepository
    var events by remember(date) {
        mutableStateOf(repository.cachedDate(date) ?: emptyList())
    }
    LaunchedEffect(date) {
        events = withContext(Dispatchers.IO) { repository.eventsForDate(date) }
    }
    return events
}
