package ir.timeir.domain.city

import ir.timeir.domain.format.TextNormalizer
import ir.timeir.domain.prayer.GeoCoordinates
import kotlinx.serialization.Serializable
import java.time.ZoneId

/**
 * A city in the bundled offline database. Each city has a stable [id], a
 * Persian [name]/[province], coordinates, and a timezone (Asia/Tehran for every
 * Iranian city; Iran has been on fixed UTC+3:30 without DST since 2022).
 */
data class City(
    val id: String,
    val name: String,
    val province: String,
    val coordinates: GeoCoordinates,
    val timezone: ZoneId,
) {
    /** Normalized key used for search matching. */
    val searchKey: String get() = TextNormalizer.searchKey(name)

    /** Normalized key of the province, for searching by province too. */
    val provinceSearchKey: String get() = TextNormalizer.searchKey(province)
}

/** JSON DTO matching `assets/cities.json`. */
@Serializable
data class CityDto(
    val id: String,
    val name: String,
    val province: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String = "Asia/Tehran",
)

/** Converts a [CityDto] to the domain [City] model. */
fun CityDto.toCity(): City = City(
    id = id,
    name = name,
    province = province,
    coordinates = GeoCoordinates(latitude, longitude),
    timezone = ZoneId.of(timezone),
)
