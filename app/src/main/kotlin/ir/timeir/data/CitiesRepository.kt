package ir.timeir.data

import android.content.Context
import ir.timeir.domain.city.City
import ir.timeir.domain.city.CityParser
import ir.timeir.domain.city.CitySearch
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Loads the bundled offline city database (assets/cities.json) and provides
 * lookup, search and nearest-city fallback.
 */
class CitiesRepository(context: Context) {

    val cities: List<City> = CityParser.parse(readCities(context))

    fun findById(id: String): City? = cities.firstOrNull { it.id == id }

    fun search(query: String, limit: Int = 30): List<City> = CitySearch.search(query, cities, limit)

    /** Returns the city closest to the given coordinates (haversine distance). */
    fun nearest(latitude: Double, longitude: Double): City? =
        cities.minByOrNull { haversineKm(latitude, longitude, it.coordinates.latitude, it.coordinates.longitude) }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    private fun readCities(context: Context): String =
        context.assets.open("cities.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
}
