package ir.timeir.domain.prayer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Geographical coordinates of a location. */
data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(latitude in -90.0..90.0) { "Invalid latitude: $latitude" }
        require(longitude in -180.0..180.0) { "Invalid longitude: $longitude" }
    }
}

/** Juristic school used to compute Asr. */
enum class AsrJuristic {
    SHAFI,
    HANAFI,
}

/** Per-prayer minute offsets, added to each computed time. */
data class PrayerOffsets(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val sunset: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0,
    val midnight: Int = 0,
) {
    fun offsetFor(type: PrayerType): Int = when (type) {
        PrayerType.FAJR -> fajr
        PrayerType.SUNRISE -> sunrise
        PrayerType.DHUHR -> dhuhr
        PrayerType.ASR -> asr
        PrayerType.SUNSET -> sunset
        PrayerType.MAGHRIB -> maghrib
        PrayerType.ISHA -> isha
        PrayerType.MIDNIGHT -> midnight
    }
}

/**
 * The set of prayer times shown and scheduled by the app. The six times in the
 * product spec are FAJR, SUNRISE, DHUHR, SUNSET, MAGHRIB and MIDNIGHT; ASR and
 * ISHA are also computed so the Asr juristic setting and the Isha angle of the
 * University of Tehran method are meaningful.
 */
enum class PrayerType(val persianName: String) {
    FAJR("اذان صبح"),
    SUNRISE("طلوع آفتاب"),
    DHUHR("اذان ظهر"),
    ASR("اذان عصر"),
    SUNSET("غروب آفتاب"),
    MAGHRIB("اذان مغرب"),
    ISHA("اذان عشا"),
    MIDNIGHT("نیمه‌شب شرعی");

    /** Whether an azan is called at this time (sunrise, sunset and midnight are not). */
    val isAzan: Boolean get() = this in AZAN_TYPES

    companion object {
        /** The times at which an azan is called; azan alarms only apply to these. */
        val AZAN_TYPES: Set<PrayerType> = setOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
    }
}

/** A single prayer time as an absolute local instant. */
data class PrayerTime(val type: PrayerType, val time: ZonedDateTime)

/**
 * The calculation parameters for a location/date. The defaults implement the
 * "Institute of Geophysics, University of Tehran" method (Fajr 17.7°, Isha 14°,
 * Maghrib 4.5°).
 */
data class PrayerParameters(
    val fajrAngle: Double = 17.7,
    val ishaAngle: Double = 14.0,
    val maghribAngle: Double = 4.5,
    val asrJuristic: AsrJuristic = AsrJuristic.SHAFI,
    val offsets: PrayerOffsets = PrayerOffsets(),
)

/** A named calculation method, exposed as a user setting. */
enum class PrayerCalculationMethod(
    val persianName: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val maghribAngle: Double,
) {
    TEHRAN("دانشگاه تهران", 17.7, 14.0, 4.5),
    MUSLIM_WORLD_LEAGUE("اتحادیه جهانی مسلمانان", 18.0, 17.0, 0.0),
    NORTH_AMERICA("آمریکای شمالی (ISNA)", 15.0, 15.0, 0.0);

    fun toParameters(asrJuristic: AsrJuristic, offsets: PrayerOffsets) =
        PrayerParameters(fajrAngle, ishaAngle, maghribAngle, asrJuristic, offsets)
}

/**
 * All prayer times for a single local date at a location.
 */
data class DailyPrayerTimes(
    val date: LocalDate,
    val zoneId: ZoneId,
    val times: Map<PrayerType, ZonedDateTime>,
) {
    init {
        require(times.values.all { it.zone == zoneId }) { "Times must be in $zoneId" }
    }

    fun timeFor(type: PrayerType): ZonedDateTime? = times[type]

    /** Prayer times for this day in chronological order. */
    val ordered: List<PrayerTime>
        get() = times.map { (t, z) -> PrayerTime(t, z) }.sortedBy { it.time.toInstant() }

    /** The next prayer on this day strictly after [now], or null if all passed. */
    fun nextOnDay(now: ZonedDateTime): PrayerTime? =
        ordered.firstOrNull { it.time.toInstant().isAfter(now.toInstant()) }
}
