package ir.timeir.domain.format

import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * A precise age measured on the Jalali calendar: full Jalali years, months and
 * days, plus total days/weeks and the number of days until the next birthday.
 */
data class AgeBreakdown(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val totalWeeks: Long,
    val nextBirthday: LocalDate,
    val daysToNextBirthday: Long,
)

/**
 * Computes exact ages between a birth date and a reference date.
 *
 * Years/months/days are counted on the Jalali calendar (the calendar the app
 * shows everywhere), so a birthday that falls on 30 Esfand is handled the same
 * way anniversaries are. The next birthday is clamped to the month length.
 */
object AgeCalculator {

    /** Age of a person born on [birth] on [on], or null when [birth] is after [on]. */
    fun between(birth: LocalDate, on: LocalDate): AgeBreakdown? {
        if (birth.isAfter(on)) return null
        val b = JalaliDate.fromGregorian(birth)
        val o = JalaliDate.fromGregorian(on)

        var years = o.year - b.year
        var months = o.month - b.month
        var days = o.day - b.day

        if (days < 0) {
            months -= 1
            val previousMonth = if (o.month == 1) 12 else o.month - 1
            val previousYear = if (o.month == 1) o.year - 1 else o.year
            days += JalaliCalendar.monthLength(previousYear, previousMonth)
        }
        if (months < 0) {
            months += 12
            years -= 1
        }

        val nextBirthday = nextBirthday(birth, on)
        val totalDays = ChronoUnit.DAYS.between(birth, on)
        return AgeBreakdown(
            years = years.coerceAtLeast(0),
            months = months.coerceIn(0, 11),
            days = days.coerceAtLeast(0),
            totalDays = totalDays,
            totalWeeks = totalDays / 7,
            nextBirthday = nextBirthday,
            daysToNextBirthday = ChronoUnit.DAYS.between(on, nextBirthday).coerceAtLeast(0),
        )
    }

    /** The next occurrence of [birth]'s Jalali month/day on or after [on]. */
    fun nextBirthday(birth: LocalDate, on: LocalDate): LocalDate {
        val b = JalaliDate.fromGregorian(birth)
        val o = JalaliDate.fromGregorian(on)
        val thisYear = occurrence(b, o.year)
        return if (!thisYear.isBefore(on)) thisYear else occurrence(b, o.year + 1)
    }

    private fun occurrence(birth: JalaliDate, year: Int): LocalDate {
        val lastDay = JalaliCalendar.monthLength(year, birth.month)
        return JalaliDate(year, birth.month, birth.day.coerceAtMost(lastDay)).toGregorian()
    }
}
