package ir.timeir.data

import android.content.Context
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.event.EventCatalog
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.event.EventParser
import ir.timeir.domain.event.EventResolver
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads every JSON holiday catalog under `assets/events` and resolves them onto
 * the Jalali calendar. When a catalog matches the requested year exactly its
 * dates are used verbatim (source of truth); otherwise events are resolved from
 * their native calendar (lunar events marked unverified).
 *
 * Catalog parsing (a ~195 KB JSON file) is **lazy** so creating the repository
 * on the main thread at app startup costs nothing; [preload] warms it on a
 * background thread, and the UI reads through helpers that never block the main
 * thread. Resolved years are cached per year, so month/day lookups later are
 * plain map reads.
 */
class EventsRepository(context: Context) {

    private val appContext = context.applicationContext

    private val catalogsHolder = lazy { readAll(appContext) }
    private val catalogs: List<EventCatalog> get() = catalogsHolder.value

    private val resolvers = ConcurrentHashMap<Int, EventResolver>()

    /** Jalali year described by the bundled catalog (1405). */
    val sourceYear: Int get() = catalogs.firstOrNull()?.sourceYear ?: 0

    /** Parses the bundled catalog now; call this from a background thread at startup. */
    fun preload() {
        catalogs
    }

    /** Events on a specific Jalali date, holidays first. */
    fun eventsForDate(date: JalaliDate): List<EventOccurrence> =
        resolverFor(date.year).occurrencesForDate(date)

    /** Events in a month, keyed by day-of-month. */
    fun eventsForMonth(year: Int, month: Int): Map<Int, List<EventOccurrence>> =
        resolverFor(year).occurrencesForYear(year)
            .filterKeys { it.month == month }
            .mapKeys { it.key.day }

    /**
     * Events of a month if [year] has already been resolved, or null when the
     * catalog still has to be parsed. Never blocks on parsing.
     */
    fun cachedMonth(year: Int, month: Int): Map<Int, List<EventOccurrence>>? =
        resolvers[year]?.cachedYear(year)
            ?.filterKeys { it.month == month }
            ?.mapKeys { it.key.day }

    /**
     * Events of a date if [year] has already been resolved, or null otherwise
     * (see [cachedMonth]). A resolved year with no event on this date returns an
     * empty list.
     */
    fun cachedDate(date: JalaliDate): List<EventOccurrence>? =
        resolvers[date.year]?.cachedYear(date.year)?.get(date)

    private fun resolverFor(year: Int): EventResolver =
        resolvers.computeIfAbsent(year) { y ->
            (catalogs.firstOrNull { it.sourceYear == y } ?: catalogs.first()).resolver()
        }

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
