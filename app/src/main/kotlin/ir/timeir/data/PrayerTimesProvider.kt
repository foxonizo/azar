package ir.timeir.data

import ir.timeir.domain.city.City
import ir.timeir.domain.prayer.DailyPrayerTimes
import ir.timeir.domain.prayer.PrayerParameters
import ir.timeir.domain.prayer.PrayerTimesCalculator
import java.time.LocalDate

/**
 * Computes today's and tomorrow's prayer times for a city so the prayer screen,
 * the day summary and any future surface share one implementation.
 *
 * Parameters are fixed to the University of Tehran method (the app does not
 * expose per-prayer offsets or juristic settings; see DECISIONS.md).
 */
class PrayerTimesProvider(
    private val calculator: PrayerTimesCalculator,
) {
    fun parameters(): PrayerParameters = PrayerParameters()

    /**
     * Prayer times for [today] (defaults to the city's current date) and the
     * day after it, both in the city's timezone.
     */
    fun todayAndTomorrow(
        city: City,
        parameters: PrayerParameters = parameters(),
        today: LocalDate = LocalDate.now(city.timezone),
    ): Pair<DailyPrayerTimes, DailyPrayerTimes> {
        val todayTimes = calculator.calculate(today, city.timezone, city.coordinates, parameters)
        val tomorrowTimes = calculator.calculate(today.plusDays(1), city.timezone, city.coordinates, parameters)
        return todayTimes to tomorrowTimes
    }

    /** Today's times for [city], or null if the calculation fails. */
    fun today(city: City, date: LocalDate = LocalDate.now(city.timezone)): DailyPrayerTimes? =
        runCatching { calculator.calculate(date, city.timezone, city.coordinates, parameters()) }.getOrNull()
}
