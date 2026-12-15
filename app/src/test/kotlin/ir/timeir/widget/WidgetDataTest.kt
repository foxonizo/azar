package ir.timeir.widget

import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.PlannerData
import ir.timeir.domain.planner.TaskItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The month grid must start on Saturday and cover exactly the days of the month,
 * because the large widget (and the calendar screen) rely on it. The marker
 * computation decides which days get colored dots in the large widget.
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

    @Test
    fun `markers map tasks journal pages and anniversaries to their day in the month`() {
        val azar5 = JalaliDate(1405, 9, 5).toGregorian()
        val azar20 = JalaliDate(1405, 9, 20).toGregorian()
        val dayInDey = JalaliDate(1405, 10, 2).toGregorian()
        val data = PlannerData(
            tasks = listOf(
                TaskItem(id = "t1", date = azar5, title = "a"),
                TaskItem(id = "t2", date = azar5, title = "b"),
                TaskItem(id = "t3", date = dayInDey, title = "c"),
            ),
            journal = listOf(JournalPage(id = "p1", date = azar20)),
            anniversaries = listOf(
                Anniversary(id = "a1", title = "esfand", month = 12, day = 30, startYear = 1400),
                Anniversary(
                    id = "m1",
                    title = "monthly",
                    month = 2,
                    day = 31,
                    startYear = 1405,
                    recurrence = AnniversaryRecurrence.MONTHLY,
                ),
            ),
        )
        val azar = WidgetData.markers(data, 1405, 9)
        assertEquals(setOf(5), azar.taskDays)
        assertEquals(setOf(20), azar.journalDays)
        // Monthly anniversary on day 31 is clamped to 30 in the 30-day month Azar.
        assertEquals(setOf(30), azar.anniversaryDays)

        val esfand1405 = WidgetData.markers(data, 1405, 12)
        val esfandLast = JalaliDate(1405, 12, JalaliDate(1405, 12, 1).monthLength).day
        assertEquals(setOf(esfandLast), esfand1405.anniversaryDays)

        val dey = WidgetData.markers(data, 1405, 10)
        assertEquals(setOf(2), dey.taskDays)
        assertTrue(dey.journalDays.isEmpty())
        assertEquals(setOf(30), dey.anniversaryDays)
    }
}
