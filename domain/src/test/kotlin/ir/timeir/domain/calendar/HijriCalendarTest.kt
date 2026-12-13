package ir.timeir.domain.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HijriCalendarTest {

    @Test
    fun `round-trips gregorian to hijri and back`() {
        for (g in listOf(
            LocalDate.of(2026, 3, 21),
            LocalDate.of(2026, 12, 13),
            LocalDate.of(2024, 2, 29),
            LocalDate.of(2025, 3, 20),
        )) {
            val hijri = HijriCalendar.fromGregorian(g)
            assertEquals(g, HijriCalendar.toGregorian(hijri))
        }
    }

    @Test
    fun `hijri month lengths are 29 or 30`() {
        for (m in 1..12) {
            val len = HijriCalendar.monthLength(1447, m)
            assert(len == 29 || len == 30) { "month $m length $len" }
        }
    }

    @Test
    fun `reports hijri date of reference anchors`() {
        // Informational: shows the Umm al-Qura Hijri date for the anchors, which
        // can be compared against the events data (which uses its own Hijri).
        val anchors = mapOf(
            "2026-03-21 (1 Farvardin 1405)" to LocalDate.of(2026, 3, 21),
            "2026-12-13 (22 Azar 1405)" to LocalDate.of(2026, 12, 13),
        )
        for ((label, date) in anchors) {
            val h = HijriCalendar.fromGregorian(date)
            println("Hijri of $label = ${h.year}/${h.month}/${h.day}")
        }
    }
}
