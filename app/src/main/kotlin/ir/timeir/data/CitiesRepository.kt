package ir.timeir.data

import android.content.Context
import ir.timeir.domain.city.City
import ir.timeir.domain.city.CityParser
import ir.timeir.domain.city.CitySearch

/**
 * Loads the bundled offline city database from `assets/cities.json` once and
 * answers id/search lookups. The file is ~24 KB, so it is parsed lazily on the
 * first access and kept in memory; no network or location permission is used.
 */
class CitiesRepository(context: Context) {

    private val appContext = context.applicationContext

    private val cities: List<City> by lazy {
        runCatching {
            val text = appContext.assets.open("cities.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            CityParser.parse(text)
        }.getOrDefault(emptyList())
    }

    /** All cities, Tehran first (the default). */
    fun all(): List<City> = cities.sortedBy { if (it.id == DEFAULT_CITY_ID) 0 else 1 }

    /** The city with [id], or the default city when it is unknown. */
    fun findById(id: String): City? =
        cities.firstOrNull { it.id == id } ?: cities.firstOrNull { it.id == DEFAULT_CITY_ID }

    /** Full-text search over name and province. */
    fun search(query: String, limit: Int = 40): List<City> = CitySearch.search(query, all(), limit)

    companion object {
        const val DEFAULT_CITY_ID = "tehran"
    }
}
