package ir.timeir.domain.prayer

import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.SunnahTimes
import com.batoulapps.adhan.data.DateComponents
import com.batoulapps.adhan.data.TimeComponents
import com.batoulapps.adhan.internal.SolarTime
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Computes prayer times for a location and local date.
 *
 * The implementation delegates the solar-astronomical arithmetic to the
 * `com.batoulapps.adhan:adhan` library and adds the Maghrib and Midnight times
 * that the library does not model directly:
 *  - MAGHRIB is the moment the sun reaches [PrayerParameters.maghribAngle]
 *    below the horizon (4.5° for the University of Tehran method), computed
 *    via [SolarTime.hourAngle]. When [PrayerParameters.maghribAngle] is 0,
 *    Maghrib equals sunset.
 *  - MIDNIGHT is the midpoint between sunset and the following day's Fajr
 *    (the Shar'i midnight), computed via [SunnahTimes].
 *
 * Per-prayer offsets are applied after rounding, so a single, uniform code path
 * handles all eight times.
 */
interface PrayerTimesCalculator {
    /** @throws PrayerCalculationException if the times cannot be computed. */
    fun calculate(
        date: LocalDate,
        zoneId: ZoneId,
        coordinates: GeoCoordinates,
        parameters: PrayerParameters,
    ): DailyPrayerTimes
}

class PrayerCalculationException(message: String) : Exception(message)

class AdhanPrayerTimesCalculator : PrayerTimesCalculator {

    override fun calculate(
        date: LocalDate,
        zoneId: ZoneId,
        coordinates: GeoCoordinates,
        parameters: PrayerParameters,
    ): DailyPrayerTimes {
        val dateComponents = DateComponents(date.year, date.monthValue, date.dayOfMonth)
        val libCoordinates = Coordinates(coordinates.latitude, coordinates.longitude)

        val calcParameters = CalculationParameters(parameters.fajrAngle, parameters.ishaAngle)
        calcParameters.madhab = when (parameters.asrJuristic) {
            AsrJuristic.SHAFI -> Madhab.SHAFI
            AsrJuristic.HANAFI -> Madhab.HANAFI
        }
        // Offsets are applied explicitly below (rather than via the library's
        // `adjustments`) so Maghrib/Midnight share the same code path.

        val prayerTimes = PrayerTimes(libCoordinates, dateComponents, calcParameters)
        val fajr = prayerTimes.fajr
        val sunrise = prayerTimes.sunrise
        val dhuhr = prayerTimes.dhuhr
        val asr = prayerTimes.asr
        val sunset = prayerTimes.maghrib // library "maghrib" == sunset (0°)
        val isha = prayerTimes.isha

        if (fajr == null || sunrise == null || dhuhr == null || asr == null ||
            sunset == null || isha == null
        ) {
            throw PrayerCalculationException("Failed to compute prayer times for $date at $coordinates")
        }

        val maghrib = if (parameters.maghribAngle > 0.0) {
            computeMaghrib(libCoordinates, dateComponents, parameters.maghribAngle)
                ?: throw PrayerCalculationException("Failed to compute maghrib for $date at $coordinates")
        } else {
            sunset
        }
        val midnight = SunnahTimes(prayerTimes).middleOfTheNight

        val result = linkedMapOf<PrayerType, ZonedDateTime>()
        fun put(type: PrayerType, instant: java.util.Date) {
            result[type] = roundToMinute(instant.toInstant().atZone(zoneId))
                .plusMinutes(parameters.offsets.offsetFor(type).toLong())
        }
        put(PrayerType.FAJR, fajr)
        put(PrayerType.SUNRISE, sunrise)
        put(PrayerType.DHUHR, dhuhr)
        put(PrayerType.ASR, asr)
        put(PrayerType.SUNSET, sunset)
        put(PrayerType.ISHA, isha)
        put(PrayerType.MAGHRIB, maghrib)
        put(PrayerType.MIDNIGHT, midnight)

        return DailyPrayerTimes(date, zoneId, result)
    }

    /**
     * Returns the moment the sun reaches [angle] degrees below the horizon
     * after transit, as a UTC instant, or null if it cannot be computed.
     */
    private fun computeMaghrib(
        coordinates: Coordinates,
        dateComponents: DateComponents,
        angle: Double,
    ): java.util.Date? {
        val solarTime = SolarTime(dateComponents, coordinates)
        val hours = solarTime.hourAngle(-angle, true)
        val timeComponents = TimeComponents.fromDouble(hours) ?: return null
        return timeComponents.dateComponents(dateComponents)
    }

    private fun roundToMinute(zdt: ZonedDateTime): ZonedDateTime =
        if (zdt.second >= 30) {
            zdt.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
        } else {
            zdt.truncatedTo(ChronoUnit.MINUTES)
        }
}
