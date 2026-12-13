package ir.timeir.domain.calendar

import java.time.LocalDate

/**
 * A date in the Solar Hijri (Jalali) calendar.
 *
 * Months are 1..12. The year is the astronomical Jalali year used in Iran
 * (e.g. 1405 corresponds to 2026-03-21 .. 2027-03-20).
 */
data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int,
) : Comparable<JalaliDate> {

    init {
        require(month in 1..12) { "Invalid Jalali month: $month" }
        require(day in 1..JalaliCalendar.monthLength(year, month)) {
            "Invalid Jalali day: $year/$month/$day"
        }
    }

    val monthLength: Int get() = JalaliCalendar.monthLength(year, month)

    /** The weekday of this date (Saturday-first). */
    val weekday: Weekday get() = JalaliCalendar.weekday(this)

    /** Converts this date to the proleptic ISO (Gregorian) date. */
    fun toGregorian(): LocalDate = JalaliCalendar.toGregorian(this)

    fun isLeapYear(): Boolean = JalaliCalendar.isLeapYear(year)

    /** Returns the date [days] days after (or before, if negative) this date. */
    fun plusDays(days: Long): JalaliDate = JalaliCalendar.fromGregorian(toGregorian().plusDays(days))

    override fun compareTo(other: JalaliDate): Int {
        var c = year.compareTo(other.year)
        if (c != 0) return c
        c = month.compareTo(other.month)
        if (c != 0) return c
        return day.compareTo(other.day)
    }

    override fun toString(): String = "$year/$month/$day"

    companion object {
        /** The Jalali date corresponding to a proleptic ISO (Gregorian) date. */
        fun fromGregorian(date: LocalDate): JalaliDate = JalaliCalendar.fromGregorian(date)
    }
}
