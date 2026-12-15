package ir.timeir.domain.planner

import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import java.time.LocalDate

/**
 * Pure date arithmetic for yearly anniversaries that follow the Jalali
 * calendar. All functions work on ISO [LocalDate]s so they can be compared with
 * task dates directly.
 */
object AnniversaryDates {

    /**
     * The anniversary date in the given Jalali [jalaliYear]. If the stored day
     * does not exist in that year's month (30 Esfand in a common year, or any
     * out-of-range day) it is clamped to the last day of the month.
     */
    fun occurrenceInYear(anniversary: Anniversary, jalaliYear: Int): LocalDate {
        val month = anniversary.month.coerceIn(1, 12)
        val lastDay = JalaliCalendar.monthLength(jalaliYear, month)
        val day = anniversary.day.coerceIn(1, lastDay)
        return JalaliDate(jalaliYear, month, day).toGregorian()
    }

    /**
     * The first occurrence on or after [from]. When today is the anniversary
     * this returns today.
     */
    fun nextOccurrence(anniversary: Anniversary, from: LocalDate): LocalDate {
        val j = JalaliDate.fromGregorian(from)
        val thisYear = occurrenceInYear(anniversary, j.year)
        return if (!thisYear.isBefore(from)) thisYear else occurrenceInYear(anniversary, j.year + 1)
    }

    /**
     * Whether [date] is the anniversary day in its Jalali year. This is the
     * same rule [occurrenceInYear] uses, so markers, lists and reminders agree.
     */
    fun occursOn(anniversary: Anniversary, date: LocalDate): Boolean =
        occurrenceInYear(anniversary, JalaliDate.fromGregorian(date).year) == date

    /**
     * How many years have passed since [Anniversary.startYear] on [on]. Zero on
     * the first occurrence; can be negative if the start year is in the future.
     */
    fun yearsSince(anniversary: Anniversary, on: LocalDate): Int =
        JalaliDate.fromGregorian(on).year - anniversary.startYear
}
