package ir.timeir.domain.city

import kotlinx.serialization.json.Json

/**
 * Parses the `assets/cities.json` file into a list of [City].
 */
object CityParser {

    private val json = Json { ignoreUnknownKeys = true }

    /** @throws IllegalArgumentException on malformed input. */
    fun parse(text: String): List<City> {
        val dtos = json.decodeFromString<List<CityDto>>(text)
        val cities = dtos.map { dto ->
            require(dto.id.isNotBlank()) { "City with blank id" }
            require(dto.name.isNotBlank()) { "City '${dto.id}' has blank name" }
            require(dto.latitude in -90.0..90.0) { "City '${dto.id}' has invalid latitude" }
            require(dto.longitude in -180.0..180.0) { "City '${dto.id}' has invalid longitude" }
            dto.toCity()
        }
        val ids = cities.map { it.id }
        require(ids.size == ids.toSet().size) { "Duplicate city ids in cities.json" }
        return cities
    }
}
