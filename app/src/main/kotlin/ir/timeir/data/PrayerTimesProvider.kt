package ir.timeir.data

import ir.timeir.domain.city.City
import ir.timeir.domain.prayer.DailyPrayerTimes
import ir.timeir.domain.prayer.PrayerParameters
import ir.timeir.domain.prayer.PrayerTimesCalculator
import java.time.LocalDate

/**
 * Builds [PrayerParameters] from settings and computes today's and tomorrow's
 * prayer times for a city, so the ViewModels, the date notification and the
 * alarm scheduler all share one implementation.
 */
class PrayerTimesProvider(private val calculator: PrayerTimesCalculator) {

    fun parameters(settings: AppSettings): PrayerParameters =
        settings.calculationMethod.toParameters(settings.asrJuristic, settings.prayerSettings.offsets)

    /** [today] and [tomorrow] prayer times in the city's timezone. */
    fun todayAndTomorrow(city: City, parameters: PrayerParameters): Pair<DailyPrayerTimes, DailyPrayerTimes> {
        val today = LocalDate.now(city.timezone)
        val todayTimes = calculator.calculate(today, city.timezone, city.coordinates, parameters)
        val tomorrowTimes = calculator.calculate(today.plusDays(1), city.timezone, city.coordinates, parameters)
        return todayTimes to tomorrowTimes
    }
}
