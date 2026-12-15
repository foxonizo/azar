package ir.timeir.domain.planner

import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import java.time.LocalDate

/**
 * Pure date arithmetic for anniversaries that follow the Jalali calendar.
 *
 * A yearly anniversary (`سالگرد`) repeats on a Jalali month/day every year; a
 * monthly anniversary (`ماهگرد`) repeats on a Jalali day of every month. In both
 * cases the stored day is clamped to the length of the target month. All
 * functions work on ISO [LocalDate]s so they can be compared with task dates
 * directly.
 */
object AnniversaryDates {

    private fun dateInMonth(anniversary: Anniversary, jalaliYear: Int, jalaliMonth: Int): LocalDate {
        val month = jalaliMonth.coerceIn(1, 12)
        val lastDay = JalaliCalendar.monthLength(jalaliYear, month)
        val day = anniversary.day.coerceIn(1, lastDay)
        return JalaliDate(jalaliYear, month, day).toGregorian()
    }

    /** The date of the first occurrence in [Anniversary.startYear]/[Anniversary.month]. */
    fun firstOccurrence(anniversary: Anniversary): LocalDate =
        dateInMonth(anniversary, anniversary.startYear, anniversary.month.coerceIn(1, 12))

    /**
     * The yearly occurrence in the given Jalali [jalaliYear]. If the stored day
     * does not exist in that year's month (30 Esfand in a common year, or any
     * out-of-range day) it is clamped to the last day of the month.
     */
    fun occurrenceInYear(anniversary: Anniversary, jalaliYear: Int): LocalDate {
        val month = anniversary.month.coerceIn(1, 12)
        return dateInMonth(anniversary, jalaliYear, month)
    }

    /**
     * The occurrence of [anniversary] in a specific Jalali month, or null when a
     * yearly anniversary does not fall in that month.
     */
    fun occurrenceInMonth(anniversary: Anniversary, jalaliYear: Int, jalaliMonth: Int): LocalDate? =
        when (anniversary.recurrence) {
            AnniversaryRecurrence.YEARLY -> {
                val month = anniversary.month.coerceIn(1, 12)
                if (month == jalaliMonth) dateInMonth(anniversary, jalaliYear, month) else null
            }
            AnniversaryRecurrence.MONTHLY -> dateInMonth(anniversary, jalaliYear, jalaliMonth)
        }

    /**
     * The first occurrence on or after [from]. When today is the anniversary
     * this returns today.
     */
    fun nextOccurrence(anniversary: Anniversary, from: LocalDate): LocalDate {
        val j = JalaliDate.fromGregorian(from)
        return when (anniversary.recurrence) {
            AnniversaryRecurrence.YEARLY -> {
                val thisYear = occurrenceInYear(anniversary, j.year)
                if (!thisYear.isBefore(from)) thisYear else occurrenceInYear(anniversary, j.year + 1)
            }
            AnniversaryRecurrence.MONTHLY -> {
                val thisMonth = dateInMonth(anniversary, j.year, j.month)
                if (!thisMonth.isBefore(from)) {
                    thisMonth
                } else {
                    val nextYear = if (j.month == 12) j.year + 1 else j.year
                    val nextMonth = if (j.month == 12) 1 else j.month + 1
                    dateInMonth(anniversary, nextYear, nextMonth)
                }
            }
        }
    }

    /**
     * Whether [date] is an occurrence of [anniversary]. This is the same rule
     * the month grid, boards and reminders use, so they always agree.
     */
    fun occursOn(anniversary: Anniversary, date: LocalDate): Boolean {
        val j = JalaliDate.fromGregorian(date)
        return occurrenceInMonth(anniversary, j.year, j.month) == date
    }

    /**
     * How many years have passed since [Anniversary.startYear] on [on]. Zero on
     * the first occurrence; can be negative if the start year is in the future.
     */
    fun yearsSince(anniversary: Anniversary, on: LocalDate): Int =
        JalaliDate.fromGregorian(on).year - anniversary.startYear

    /**
     * How many Jalali months have passed since the start month of a monthly
     * anniversary on [on]. Zero in the start month; can be negative if the
     * start is in the future.
     */
    fun monthsSince(anniversary: Anniversary, on: LocalDate): Int {
        val j = JalaliDate.fromGregorian(on)
        val startMonth = anniversary.month.coerceIn(1, 12)
        return (j.year - anniversary.startYear) * 12 + (j.month - startMonth)
    }
}
