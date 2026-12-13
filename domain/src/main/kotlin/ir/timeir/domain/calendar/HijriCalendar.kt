package ir.timeir.domain.calendar

import java.time.LocalDate

/**
 * A date in the Islamic (Hijri) lunar calendar.
 *
 * The app uses the conventional, arithmetic (tabular) Hijri calendar — see
 * [HijriCalendar] — for display and for resolving lunar events. Iran observes
 * lunar occasions by moon sighting, so the observed date can differ from this
 * computed date by one day; see `docs/EVENTS_TO_VERIFY.md`.
 */
data class HijriDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    init {
        require(month in 1..12) { "Invalid Hijri month: $month" }
        require(day in 1..30) { "Invalid Hijri day: $day" }
    }
}

/**
 * Conversion between the conventional tabular (arithmetic) Hijri calendar and
 * the proleptic ISO calendar.
 *
 * The tabular calendar is purely arithmetic: a 30-year cycle of 11 leap years,
 * odd months of 30 days and even months of 29 (Dhu al-Hijjah gains the leap
 * day). It is deterministic and matches the conventional lunar date (قمری
 * قراردادی) used by most Persian calendar tools, unlike `java.time`'s
 * Umm al-Qura chronology which can differ by a day.
 *
 * Epoch: 1 Muharram 1 AH = Friday 16 July 622 CE (Julian) = 19 July 622 CE
 * (proleptic Gregorian).
 *
 * Note: Iranian official religious dates are set by moon sighting and may shift
 * one day from this computed date. The app therefore treats lunar dates derived
 * from this calendar as unverified (see [ir.timeir.domain.event.EventOccurrence.verified]).
 */
object HijriCalendar {

    private val epochDay: Long = LocalDate.of(622, 7, 19).toEpochDay()

    /** True if the Hijri [year] is a leap year (Dhu al-Hijjah has 30 days). */
    fun isLeapYear(year: Int): Boolean =
        leapCountBefore(year + 1) - leapCountBefore(year) == 1L

    /** Number of days in the given Hijri [month] (1..12) of [year]. */
    fun monthLength(year: Int, month: Int): Int = when {
        month < 1 || month > 12 -> throw IllegalArgumentException("Invalid Hijri month: $month")
        month == 12 -> if (isLeapYear(year)) 30 else 29
        month % 2 == 1 -> 30
        else -> 29
    }

    /** The Hijri date corresponding to a proleptic ISO (Gregorian) date. */
    fun fromGregorian(date: LocalDate): HijriDate {
        val days = date.toEpochDay() - epochDay
        require(days >= 0) { "Date $date is before the Hijri epoch" }
        val year = ((30 * days + 10646) / 10631).toInt()
        var dayOfYear = (days - daysToYearStart(year) + 1).toInt()
        var month = 1
        while (dayOfYear > monthLength(year, month)) {
            dayOfYear -= monthLength(year, month)
            month++
        }
        return HijriDate(year, month, dayOfYear)
    }

    /** The proleptic ISO (Gregorian) date corresponding to a Hijri date. */
    fun toGregorian(date: HijriDate): LocalDate =
        LocalDate.ofEpochDay(epochDay + daysToYearStart(date.year) + dayOfYear(date) - 1)

    private fun daysToYearStart(year: Int): Long = (year - 1L) * 354 + leapCountBefore(year)

    /** Number of leap years among Hijri years 1..(year-1). */
    private fun leapCountBefore(year: Int): Long = (11L * year + 3) / 30

    private fun dayOfYear(date: HijriDate): Int {
        var result = date.day
        for (m in 1 until date.month) result += monthLength(date.year, m)
        return result
    }
}
