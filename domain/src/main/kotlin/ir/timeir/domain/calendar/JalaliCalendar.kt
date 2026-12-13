package ir.timeir.domain.calendar

import java.time.LocalDate
import java.time.temporal.ChronoField

/**
 * Pure-Kotlin implementation of the Solar Hijri (Jalali) calendar.
 *
 * The Jalali↔Gregorian conversion uses the arithmetic 33-year leap cycle
 * algorithm (the same one used by `jalaali-js` and the Python `jdatetime`
 * library). It matches the official Iranian calendar for the modern era and
 * is fully deterministic, so it can be unit-tested on the JVM without the
 * Android-only `android.icu.util.PersianCalendar`.
 */
object JalaliCalendar {

    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060,
        2097, 2192, 2262, 2324, 2394, 2456, 3178,
    )

    /** True if [year] is a Jalali leap year (Esfand has 30 days). */
    fun isLeapYear(year: Int): Boolean = jalCal(year, withoutLeap = false).leap == 0

    /** Number of days in [month] of the given Jalali [year] (1..12). */
    fun monthLength(year: Int, month: Int): Int {
        require(month in 1..12) { "Invalid month: $month" }
        return when {
            month <= 6 -> 31
            month <= 11 -> 30
            else -> if (isLeapYear(year)) 30 else 29
        }
    }

    /** Converts a Jalali date to its proleptic ISO (Gregorian) [LocalDate]. */
    fun toGregorian(date: JalaliDate): LocalDate {
        val r = jalCal(date.year, withoutLeap = true)
        val jdn = g2d(r.gy, 3, r.march) +
            (date.month - 1) * 31 -
            (date.month / 7) * (date.month - 7) +
            date.day - 1
        return jdnToLocalDate(jdn)
    }

    /** Converts a proleptic ISO (Gregorian) [LocalDate] to a [JalaliDate]. */
    fun fromGregorian(date: LocalDate): JalaliDate {
        val jdn = localDateToJdn(date)
        val (gy, _, _) = d2g(jdn)
        var jy = gy - 621
        val r = jalCal(jy, withoutLeap = false)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        var jm: Int
        var jd: Int
        if (k >= 0) {
            if (k <= 185) {
                jm = 1 + (k / 31)
                jd = (k % 31) + 1
            } else {
                k -= 186
                jm = 7 + (k / 30)
                jd = (k % 30) + 1
            }
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
            jm = 7 + (k / 30)
            jd = (k % 30) + 1
        }
        return JalaliDate(jy, jm, jd)
    }

    /** The [Weekday] (Saturday-first) of the given Jalali date. */
    fun weekday(date: JalaliDate): Weekday {
        val dow = toGregorian(date).get(ChronoField.DAY_OF_WEEK)
        return Weekday.fromDayOfWeek(java.time.DayOfWeek.of(dow.toInt()))
    }

    // -- internals -----------------------------------------------------------

    private data class JalCalResult(val leap: Int, val gy: Int, val march: Int)

    private fun jalCal(jy: Int, withoutLeap: Boolean): JalCalResult {
        require(jy in breaks.first()..breaks.last()) { "Jalali year out of range: $jy" }

        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0

        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ = leapJ + (jump / 33) * 8 + ((jump % 33) / 4)
            jp = jm
        }
        var n = jy - jp

        leapJ = leapJ + (n / 33) * 8 + (((n % 33) + 3) / 4)
        if ((jump % 33) == 4 && (jump - n) == 4) leapJ += 1

        val leapG = (gy / 4) - (((gy / 100) + 1) * 3 / 4) - 150
        val march = 20 + leapJ - leapG

        var leap: Int = 0
        if (!withoutLeap) {
            if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
            leap = (((n + 1) % 33) - 1) % 4
            if (leap == -1) leap = 4
        }
        return JalCalResult(leap, gy, march)
    }

    /** Gregorian date → Julian Day Number (integer). */
    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = ((gy + ((gm - 8) / 6) + 100100) * 1461) / 4 +
            (153 * ((gm + 9) % 12) + 2) / 5 +
            gd - 34840408
        d = d - (((gy + 100100 + ((gm - 8) / 6)) / 100) * 3) / 4 + 752
        return d
    }

    /** Julian Day Number → (Gregorian year, month, day). */
    private fun d2g(jdn: Int): Triple<Int, Int, Int> {
        var j = 4 * jdn + 139361631
        j = j + (((4 * jdn + 183187720) / 146097) * 3 / 4) * 4 - 3908
        val i = ((j % 1461) / 4) * 5 + 308
        val gd = ((i % 153) / 5) + 1
        val gm = ((i / 153) % 12) + 1
        val gy = (j / 1461) - 100100 + ((8 - gm) / 6)
        return Triple(gy, gm, gd)
    }

    private fun localDateToJdn(date: LocalDate): Int = g2d(date.year, date.monthValue, date.dayOfMonth)

    private fun jdnToLocalDate(jdn: Int): LocalDate {
        val (gy, gm, gd) = d2g(jdn)
        return LocalDate.of(gy, gm, gd)
    }
}
