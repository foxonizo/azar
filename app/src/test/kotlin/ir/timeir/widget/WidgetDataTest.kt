package ir.timeir.widget

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The month grid must start on Saturday and cover exactly the days of the month,
 * because the large widget (and the calendar screen) rely on it.
 */
class WidgetDataTest {

    @Test
    fun `farvardin 1405 starts on saturday`() = runBlocking {
        // 1 Farvardin 1405 = 21 March 2026, a Saturday.
        val grid = WidgetData.monthGrid(1405, 1)
        assertEquals(0, grid.leadingBlanks)
        assertEquals(31, grid.daysInMonth)
    }

    @Test
    fun `azar 1405 starts on sunday and has 30 days`() = runBlocking {
        // 1 Azar 1405 = 22 November 2026, a Sunday => one blank after Saturday.
        val grid = WidgetData.monthGrid(1405, 9)
        assertEquals(1, grid.leadingBlanks)
        assertEquals(30, grid.daysInMonth)
    }

    @Test
    fun `esfand 1403 is a leap month with 30 days`() = runBlocking {
        val grid = WidgetData.monthGrid(1403, 12)
        assertEquals(30, grid.daysInMonth)
        assertEquals(1403, grid.year)
        assertEquals(12, grid.month)
    }

    @Test
    fun `every month has a valid leading blank count`() = runBlocking {
        for (year in 1400..1410) {
            for (month in 1..12) {
                val grid = WidgetData.monthGrid(year, month)
                assertEquals("$year/$month leading", true, grid.leadingBlanks in 0..6)
                assertEquals("$year/$month days", true, grid.daysInMonth in 29..31)
            }
        }
    }
}
