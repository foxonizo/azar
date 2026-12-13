package ir.timeir.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JalaliCalendarTest {

    @Test
    fun `known anchors convert correctly`() {
        // 1 Farvardin 1405 = 2026-03-21
        assertEquals(LocalDate.of(2026, 3, 21), JalaliDate(1405, 1, 1).toGregorian())
        assertEquals(JalaliDate(1405, 1, 1), JalaliCalendar.fromGregorian(LocalDate.of(2026, 3, 21)))

        // 22 Azar 1405 = 2026-12-13
        assertEquals(LocalDate.of(2026, 12, 13), JalaliDate(1405, 9, 22).toGregorian())
        assertEquals(JalaliDate(1405, 9, 22), JalaliCalendar.fromGregorian(LocalDate.of(2026, 12, 13)))

        // 30 Esfand 1403 = 2025-03-20 (leap year, Esfand has 30 days)
        assertEquals(LocalDate.of(2025, 3, 20), JalaliDate(1403, 12, 30).toGregorian())
        assertEquals(JalaliDate(1403, 12, 30), JalaliCalendar.fromGregorian(LocalDate.of(2025, 3, 20)))

        // 1 Farvardin 1404 = 2025-03-21
        assertEquals(LocalDate.of(2025, 3, 21), JalaliDate(1404, 1, 1).toGregorian())
        assertEquals(JalaliDate(1404, 1, 1), JalaliCalendar.fromGregorian(LocalDate.of(2025, 3, 21)))
    }

    @Test
    fun `weekday of known dates`() {
        // 22 Azar 1405 is a Sunday (یکشنبه)
        assertEquals(Weekday.SUNDAY, JalaliDate(1405, 9, 22).weekday)
        // 1 Farvardin 1405 is a Saturday (شنبه)
        assertEquals(Weekday.SATURDAY, JalaliDate(1405, 1, 1).weekday)
        // 2026-12-13 is a Sunday in java.time
        assertEquals(Weekday.SUNDAY, Weekday.fromDayOfWeek(LocalDate.of(2026, 12, 13).dayOfWeek))
    }

    @Test
    fun `month lengths`() {
        val year = 1405
        // First six months have 31 days.
        for (m in 1..6) assertEquals("month $m", 31, JalaliCalendar.monthLength(year, m))
        // Next five have 30 days.
        for (m in 7..11) assertEquals("month $m", 30, JalaliCalendar.monthLength(year, m))
        // Esfand: 29 in a common year, 30 in a leap year.
        assertFalse(JalaliCalendar.isLeapYear(year))
        assertEquals(29, JalaliCalendar.monthLength(year, 12))
        assertTrue(JalaliCalendar.isLeapYear(1403))
        assertEquals(30, JalaliCalendar.monthLength(1403, 12))
    }

    @Test
    fun `leap years have 366 days`() {
        val common = 1405
        val leap = 1403
        assertEquals(365, (1..12).sumOf { JalaliCalendar.monthLength(common, it) })
        assertEquals(366, (1..12).sumOf { JalaliCalendar.monthLength(leap, it) })
    }

    @Test
    fun `round-trip over Jalali years 1300 to 1500`() {
        for (year in 1300..1500) {
            for (month in 1..12) {
                val days = JalaliCalendar.monthLength(year, month)
                for (day in 1..days) {
                    val jalali = JalaliDate(year, month, day)
                    val gregorian = jalali.toGregorian()
                    assertEquals("$jalali", jalali, JalaliCalendar.fromGregorian(gregorian))
                }
            }
        }
    }

    @Test
    fun `round-trip over Gregorian years 1900 to 2100`() {
        var date = LocalDate.of(1900, 1, 1)
        val end = LocalDate.of(2100, 1, 1)
        while (date.isBefore(end)) {
            val jalali = JalaliCalendar.fromGregorian(date)
            assertEquals(date, jalali.toGregorian())
            date = date.plusDays(1)
        }
    }

    @Test
    fun `gregorian leap day converts without error`() {
        // 2024-02-29 is a Gregorian leap day.
        val jalali = JalaliCalendar.fromGregorian(LocalDate.of(2024, 2, 29))
        assertEquals(LocalDate.of(2024, 2, 29), jalali.toGregorian())
    }

    @Test
    fun `day arithmetic across month and year boundaries`() {
        // 30 Esfand 1403 + 1 day = 1 Farvardin 1404
        assertEquals(JalaliDate(1404, 1, 1), JalaliDate(1403, 12, 30).plusDays(1))
        // 1 Farvardin 1404 - 1 day = 30 Esfand 1403
        assertEquals(JalaliDate(1403, 12, 30), JalaliDate(1404, 1, 1).plusDays(-1))
    }
}
