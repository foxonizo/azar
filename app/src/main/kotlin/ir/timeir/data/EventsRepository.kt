package ir.timeir.data

import android.content.Context
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.event.EventCatalog
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.event.EventParser
import ir.timeir.domain.event.EventResolver

/**
 * Loads every JSON holiday catalog under `assets/events` and resolves them onto
 * the Jalali calendar. When a catalog matches the requested year exactly its
 * dates are used verbatim (source of truth); otherwise events are resolved from
 * their native calendar (lunar events marked unverified).
 */
class EventsRepository(context: Context) {

    private val catalogs: List<EventCatalog> = readAll(context)

    val sourceYear: Int = catalogs.firstOrNull()?.sourceYear ?: 0

    /** Events on a specific Jalali date, holidays first. */
    fun eventsForDate(date: JalaliDate): List<EventOccurrence> =
        resolverFor(date.year).occurrencesForDate(date)

    /** Events in a month, keyed by day-of-month. */
    fun eventsForMonth(year: Int, month: Int): Map<Int, List<EventOccurrence>> =
        resolverFor(year).occurrencesForYear(year)
            .filterKeys { it.month == month }
            .mapKeys { it.key.day }

    private fun resolverFor(year: Int): EventResolver =
        (catalogs.firstOrNull { it.sourceYear == year } ?: catalogs.first()).resolver()

    private fun readAll(context: Context): List<EventCatalog> {
        val names = context.assets.list("events") ?: emptyArray()
        return names
            .filter { it.endsWith(".json") }
            .sorted()
            .map { name ->
                val text = context.assets.open("events/$name")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                EventParser.parse(text)
            }
    }
}
