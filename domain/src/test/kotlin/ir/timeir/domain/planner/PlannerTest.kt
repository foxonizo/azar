package ir.timeir.domain.planner

import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private val TEHRAN: ZoneId = ZoneId.of("Asia/Tehran")

class AnniversaryDatesTest {

    private fun anniversary(month: Int, day: Int, startYear: Int = 1400) =
        Anniversary(id = "a1", title = "تولد", month = month, day = day, startYear = startYear)

    @Test
    fun `occurrence falls on the same jalali month and day every year`() {
        val a = anniversary(month = 9, day = 12)
        for (year in 1404..1408) {
            val date = AnniversaryDates.occurrenceInYear(a, year)
            assertEquals(JalaliDate(year, 9, 12).toGregorian(), date)
        }
    }

    @Test
    fun `next occurrence is today on the anniversary itself`() {
        val a = anniversary(month = 9, day = 12)
        val onIt = JalaliDate(1405, 9, 12).toGregorian()
        assertEquals(onIt, AnniversaryDates.nextOccurrence(a, onIt))
        assertTrue(AnniversaryDates.occursOn(a, onIt))
        assertFalse(AnniversaryDates.occursOn(a, onIt.minusDays(1)))
        assertFalse(AnniversaryDates.occursOn(a, onIt.plusDays(1)))
    }

    @Test
    fun `next occurrence after the anniversary rolls over to the next jalali year`() {
        val a = anniversary(month = 9, day = 12)
        val dayAfter = JalaliDate(1405, 9, 12).toGregorian().plusDays(1)
        assertEquals(JalaliDate(1406, 9, 12).toGregorian(), AnniversaryDates.nextOccurrence(a, dayAfter))
    }

    @Test
    fun `30 esfand falls on 29 esfand in a common year`() {
        assertTrue("1403 must be a leap year", JalaliCalendar.isLeapYear(1403))
        assertFalse("1404 must be a common year", JalaliCalendar.isLeapYear(1404))
        val a = anniversary(month = 12, day = 30, startYear = 1399)

        assertEquals(JalaliDate(1403, 12, 30).toGregorian(), AnniversaryDates.occurrenceInYear(a, 1403))
        assertEquals(JalaliDate(1404, 12, 29).toGregorian(), AnniversaryDates.occurrenceInYear(a, 1404))
        assertTrue(AnniversaryDates.occursOn(a, JalaliDate(1404, 12, 29).toGregorian()))
        assertFalse(AnniversaryDates.occursOn(a, JalaliDate(1405, 1, 1).toGregorian()))

        // After 1 Farvardin 1405 the next occurrence is 29 Esfand 1405.
        val from = JalaliDate(1405, 1, 1).toGregorian()
        assertEquals(AnniversaryDates.occurrenceInYear(a, 1405), AnniversaryDates.nextOccurrence(a, from))
        // startYear = 1399, so on 1 Farvardin 1404 five years have passed.
        assertEquals(5, AnniversaryDates.yearsSince(a, JalaliDate(1404, 1, 1).toGregorian()))
    }

    @Test
    fun `years since counts jalali years`() {
        val a = anniversary(month = 5, day = 3, startYear = 1400)
        val on = JalaliDate(1405, 5, 3).toGregorian()
        assertEquals(5, AnniversaryDates.yearsSince(a, on))
        assertEquals(0, AnniversaryDates.yearsSince(a, JalaliDate(1400, 5, 3).toGregorian()))
    }

    @Test
    fun `monthly anniversary happens on its day every month and clamps short months`() {
        val monthly = Anniversary(
            id = "m1",
            title = "ماهگرد",
            month = 5,
            day = 31,
            startYear = 1405,
            recurrence = AnniversaryRecurrence.MONTHLY,
        )
        assertEquals(JalaliDate(1405, 6, 31).toGregorian(), AnniversaryDates.occurrenceInMonth(monthly, 1405, 6))
        // Months 7..11 have 30 days; 31 is clamped to 30.
        assertEquals(JalaliDate(1405, 7, 30).toGregorian(), AnniversaryDates.occurrenceInMonth(monthly, 1405, 7))
        assertTrue(AnniversaryDates.occursOn(monthly, JalaliDate(1405, 7, 30).toGregorian()))
        assertFalse(AnniversaryDates.occursOn(monthly, JalaliDate(1405, 7, 29).toGregorian()))
        // Esfand has 29 days in the common year 1405.
        assertEquals(JalaliDate(1405, 12, 29).toGregorian(), AnniversaryDates.occurrenceInMonth(monthly, 1405, 12))
        // A yearly anniversary only falls in its stored month.
        val yearly = anniversary(month = 9, day = 12)
        assertNull(AnniversaryDates.occurrenceInMonth(yearly, 1405, 8))
        assertEquals(JalaliDate(1400, 9, 12).toGregorian(), AnniversaryDates.firstOccurrence(yearly))
        assertEquals(JalaliDate(1405, 5, 31).toGregorian(), AnniversaryDates.firstOccurrence(monthly))
    }

    @Test
    fun `monthly next occurrence rolls over to the next month and year`() {
        val monthly = Anniversary(
            id = "m1",
            title = "ماهگرد",
            month = 5,
            day = 15,
            startYear = 1405,
            recurrence = AnniversaryRecurrence.MONTHLY,
        )
        val onIt = JalaliDate(1405, 9, 15).toGregorian()
        assertEquals(onIt, AnniversaryDates.nextOccurrence(monthly, onIt))
        val dayAfter = JalaliDate(1405, 9, 16).toGregorian()
        assertEquals(JalaliDate(1405, 10, 15).toGregorian(), AnniversaryDates.nextOccurrence(monthly, dayAfter))
        val afterEsfand = JalaliDate(1405, 12, 20).toGregorian()
        assertEquals(JalaliDate(1406, 1, 15).toGregorian(), AnniversaryDates.nextOccurrence(monthly, afterEsfand))
    }

    @Test
    fun `months since counts jalali months for monthly anniversaries`() {
        val monthly = Anniversary(
            id = "m1",
            title = "ماهگرد",
            month = 5,
            day = 15,
            startYear = 1404,
            recurrence = AnniversaryRecurrence.MONTHLY,
        )
        assertEquals(0, AnniversaryDates.monthsSince(monthly, JalaliDate(1404, 5, 15).toGregorian()))
        assertEquals(4, AnniversaryDates.monthsSince(monthly, JalaliDate(1404, 9, 15).toGregorian()))
        assertEquals(12, AnniversaryDates.monthsSince(monthly, JalaliDate(1405, 5, 15).toGregorian()))
    }
}

class PlannerQueriesTest {

    private val day = LocalDate.of(2026, 12, 15)
    private val nextDay = day.plusDays(1)

    private fun task(
        id: String,
        date: LocalDate = day,
        time: LocalTime? = null,
        done: Boolean = false,
        createdAt: Long = 0,
        title: String = id,
    ) = TaskItem(id = id, date = date, title = title, time = time, done = done, createdAt = createdAt)

    @Test
    fun `tasks on a day are ordered open first then by time then creation`() {
        val data = PlannerData(
            tasks = listOf(
                task("done-early", time = LocalTime.of(8, 0), done = true),
                task("no-time", time = null, createdAt = 5),
                task("late", time = LocalTime.of(18, 0)),
                task("early-late-created", time = LocalTime.of(9, 0), createdAt = 20),
                task("early", time = LocalTime.of(9, 0), createdAt = 10),
                task("other-day", date = nextDay, time = LocalTime.of(7, 0)),
            ),
        )
        val ordered = PlannerQueries.tasksOn(data, day).map { it.id }
        assertEquals(listOf("early", "early-late-created", "late", "no-time", "done-early"), ordered)
    }

    @Test
    fun `upcoming tasks skip finished and past tasks`() {
        val data = PlannerData(
            tasks = listOf(
                task("past", date = day.minusDays(1)),
                task("today", date = day),
                task("done", date = day, done = true),
                task("tomorrow", date = nextDay),
                task("next-week", date = day.plusDays(7)),
            ),
        )
        assertEquals(
            listOf("today", "tomorrow", "next-week"),
            PlannerQueries.upcomingTasks(data, day).map { it.id },
        )
    }

    @Test
    fun `tasks by day groups and sorts dates`() {
        val data = PlannerData(
            tasks = listOf(
                task("b1", date = nextDay, time = LocalTime.of(10, 0)),
                task("a2", date = day, time = LocalTime.of(11, 0)),
                task("a1", date = day, time = LocalTime.of(9, 0)),
            ),
        )
        val grouped = PlannerQueries.tasksByDay(data)
        assertEquals(listOf(day, nextDay), grouped.map { it.first })
        assertEquals(listOf("a1", "a2"), grouped[0].second.map { it.id })
        assertEquals(listOf("b1"), grouped[1].second.map { it.id })
    }

    @Test
    fun `journal pages on a day are oldest first and the book is ordered by day`() {
        val data = PlannerData(
            journal = listOf(
                JournalPage(id = "old", date = day, createdAt = 100),
                JournalPage(id = "new", date = day, createdAt = 300),
                JournalPage(id = "mid", date = day, createdAt = 200),
                JournalPage(id = "other", date = nextDay, createdAt = 999),
            ),
        )
        assertEquals(listOf("old", "mid", "new"), PlannerQueries.journalPagesOn(data, day).map { it.id })
        assertEquals(listOf("old", "mid", "new", "other"), PlannerQueries.journalPagesSorted(data).map { it.id })
        assertEquals(listOf(nextDay, day), PlannerQueries.journalByDay(data).map { it.first })
    }

    @Test
    fun `work tasks are kept apart from personal tasks`() {
        val data = PlannerData(
            tasks = listOf(
                task("personal", time = LocalTime.of(9, 0)),
                task("work", time = LocalTime.of(10, 0)).copy(work = true),
            ),
        )
        assertEquals(listOf("personal"), PlannerQueries.personalTasksOn(data, day).map { it.id })
        assertEquals(listOf("work"), PlannerQueries.workTasksOn(data, day).map { it.id })
        assertEquals(listOf(day to listOf("personal")), PlannerQueries.tasksByDay(data, work = false).map { it.first to it.second.map { t -> t.id } })
        assertEquals(listOf(day to listOf("work")), PlannerQueries.tasksByDay(data, work = true).map { it.first to it.second.map { t -> t.id } })
    }

    @Test
    fun `worked minutes include a running timer and are capped`() {
        val now = 1_000_000L
        val finished = task("finished", time = null).copy(work = true, loggedMinutes = 45)
        val running = task("running", time = null).copy(
            work = true,
            loggedMinutes = 15,
            workStartedAt = now - 10 * 60_000L,
        )
        val longRunning = task("long", time = null).copy(
            work = true,
            workStartedAt = now - 99 * 60 * 60_000L,
        )
        val data = PlannerData(tasks = listOf(finished, running, longRunning))
        assertEquals(45, finished.workedMinutes(now))
        assertEquals(25, running.workedMinutes(now))
        assertEquals(12 * 60, longRunning.workedMinutes(now))
        assertEquals(45 + 25 + 12 * 60, PlannerQueries.workedMinutesOn(data, day, now))
    }

    @Test
    fun `work log nudge skips thursday and friday`() {
        // 2026-12-17 is a Thursday and 2026-12-18 a Friday.
        val thursday = LocalDate.of(2026, 12, 17)
        val friday = LocalDate.of(2026, 12, 18)
        val saturday = LocalDate.of(2026, 12, 19)
        assertFalse(ReminderRule.isWorkDay(thursday))
        assertFalse(ReminderRule.isWorkDay(friday))
        assertTrue(ReminderRule.isWorkDay(saturday))
        assertNull(ReminderRule.workLogReminderAt(thursday, TEHRAN))
        assertNull(ReminderRule.workLogReminderAt(friday, TEHRAN))
        assertEquals(
            ZonedDateTime.of(saturday, LocalTime.of(20, 0), TEHRAN).toInstant().toEpochMilli(),
            ReminderRule.workLogReminderAt(saturday, TEHRAN),
        )

        val now = ZonedDateTime.of(friday, LocalTime.of(21, 0), TEHRAN).toInstant()
        val next = ReminderRule.nextWorkLogReminder(now, TEHRAN)!!
        assertEquals(saturday, next.date)
        assertEquals(ReminderKind.WORK_LOG, next.kind)
    }

    @Test
    fun `work log nudge is only added when enabled`() {
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 20), LocalTime.of(12, 0), TEHRAN).toInstant()
        assertTrue(ReminderRule.pendingReminders(PlannerData(), now, TEHRAN).isEmpty())
        val withNudge = ReminderRule.pendingReminders(PlannerData(), now, TEHRAN, workLogReminder = true)
        assertEquals(1, withNudge.size)
        assertEquals(ReminderKind.WORK_LOG, withNudge.single().kind)
    }

    @Test
    fun `anniversaries on a day and their next occurrences`() {
        val a1 = Anniversary(id = "a1", title = "one", month = 9, day = 25, startYear = 1400, createdAt = 1)
        val a2 = Anniversary(id = "a2", title = "two", month = 9, day = 24, startYear = 1400, createdAt = 2)
        val a3 = Anniversary(id = "a3", title = "far", month = 1, day = 1, startYear = 1400, createdAt = 3)
        val data = PlannerData(anniversaries = listOf(a1, a2, a3))

        val on24 = JalaliDate(1405, 9, 24).toGregorian()
        assertEquals(listOf("a2"), PlannerQueries.anniversariesOn(data, on24).map { it.id })

        val sorted = PlannerQueries.anniversariesByNext(data, on24)
        assertEquals(listOf("a2", "a1", "a3"), sorted.map { it.first.id })
        assertEquals(on24, sorted[0].second)
        assertEquals(JalaliDate(1405, 9, 25).toGregorian(), sorted[1].second)
        assertEquals(JalaliDate(1406, 1, 1).toGregorian(), sorted[2].second)
    }

    @Test
    fun `monthly anniversaries are returned in every month on their day`() {
        val monthly = Anniversary(
            id = "m1",
            title = "ماهگرد",
            month = 2,
            day = 7,
            startYear = 1405,
            recurrence = AnniversaryRecurrence.MONTHLY,
        )
        val data = PlannerData(anniversaries = listOf(monthly))
        for (month in 1..12) {
            assertEquals(
                "month $month",
                listOf("m1"),
                PlannerQueries.anniversariesOn(data, JalaliDate(1405, month, 7).toGregorian()).map { it.id },
            )
        }
        assertTrue(PlannerQueries.anniversariesOn(data, JalaliDate(1405, 9, 8).toGregorian()).isEmpty())

        // Next occurrence is the next month's day in the sorted list.
        val today = JalaliDate(1405, 9, 8).toGregorian()
        val next = PlannerQueries.anniversariesByNext(data, today).single()
        assertEquals(JalaliDate(1405, 10, 7).toGregorian(), next.second)
    }

    @Test
    fun `days until counts calendar days`() {
        assertEquals(0, PlannerQueries.daysUntil(day, day))
        assertEquals(1, PlannerQueries.daysUntil(day, day.plusDays(1)))
        assertEquals(-3, PlannerQueries.daysUntil(day, day.minusDays(3)))
    }

    @Test
    fun `anniversary days in a month clamps 30 esfand`() {
        val list = listOf(
            Anniversary(id = "a", title = "t", month = 12, day = 30, startYear = 1400),
            Anniversary(id = "b", title = "u", month = 9, day = 5, startYear = 1400),
            Anniversary(id = "c", title = "v", month = 9, day = 20, startYear = 1400),
        )
        assertEquals(setOf(29), ReminderRule.anniversaryDaysInMonth(list, 1404, 12))
        assertEquals(setOf(30), ReminderRule.anniversaryDaysInMonth(list, 1403, 12))
        assertEquals(setOf(5, 20), ReminderRule.anniversaryDaysInMonth(list, 1405, 9))
        assertTrue(ReminderRule.anniversaryDaysInMonth(list, 1405, 1).isEmpty())
    }

    @Test
    fun `monthly anniversary days are marked in every month with clamping`() {
        val monthly = Anniversary(
            id = "m1",
            title = "ماهگرد",
            month = 3,
            day = 31,
            startYear = 1405,
            recurrence = AnniversaryRecurrence.MONTHLY,
        )
        val list = listOf(monthly)
        assertEquals(setOf(31), ReminderRule.anniversaryDaysInMonth(list, 1405, 1))
        assertEquals(setOf(30), ReminderRule.anniversaryDaysInMonth(list, 1405, 8))
        assertEquals(setOf(29), ReminderRule.anniversaryDaysInMonth(list, 1405, 12))
        assertEquals(setOf(30), ReminderRule.anniversaryDaysInMonth(list, 1403, 12))
    }
}

class ReminderRuleTest {

    private fun task(
        id: String,
        date: LocalDate,
        time: LocalTime?,
        reminder: Boolean = true,
        done: Boolean = false,
    ) = TaskItem(id = id, date = date, title = "task $id", time = time, reminder = reminder, done = done)

    @Test
    fun `task reminder instant is the local date and time in the zone`() {
        val date = LocalDate.of(2026, 12, 20)
        val t = task("t", date, LocalTime.of(14, 30))
        val expected = ZonedDateTime.of(date, LocalTime.of(14, 30), TEHRAN).toInstant().toEpochMilli()
        assertEquals(expected, ReminderRule.taskReminderAt(t, TEHRAN))
    }

    @Test
    fun `tasks without a time, without a reminder or done get no reminder`() {
        val date = LocalDate.of(2026, 12, 20)
        assertNull(ReminderRule.taskReminderAt(task("t", date, null), TEHRAN))
        assertNull(ReminderRule.taskReminderAt(task("t", date, LocalTime.of(8, 0), reminder = false), TEHRAN))
        assertNull(ReminderRule.taskReminderAt(task("t", date, LocalTime.of(8, 0), done = true), TEHRAN))
    }

    @Test
    fun `pending reminders include future open tasks and skip past or done ones`() {
        val now = ZonedDateTime.of(2026, 12, 20, 12, 0, 0, 0, TEHRAN).toInstant()
        val today = LocalDate.of(2026, 12, 20)
        val data = PlannerData(
            tasks = listOf(
                task("past", today, LocalTime.of(11, 59)),
                task("soon", today, LocalTime.of(12, 1)),
                task("done", today, LocalTime.of(13, 0), done = true),
                task("no-reminder", today, LocalTime.of(13, 0), reminder = false),
                task("tomorrow", today.plusDays(1), LocalTime.of(7, 0)),
                task("no-time", today.plusDays(1), null),
            ),
        )
        val pending = ReminderRule.pendingReminders(data, now, TEHRAN)
        assertEquals(listOf("soon", "tomorrow"), pending.map { it.itemId })
        assertTrue(pending.all { it.kind == ReminderKind.TASK })
        assertEquals(today, pending[0].date)
    }

    @Test
    fun `alarm only reminders are scheduled and disabling both skips them`() {
        val date = LocalDate.of(2026, 12, 20)
        val alarmTask = TaskItem(
            id = "alarm-task",
            date = date,
            title = "alarm task",
            time = LocalTime.of(9, 0),
            reminder = false,
            alarm = true,
        )
        assertEquals(
            ZonedDateTime.of(date, LocalTime.of(9, 0), TEHRAN).toInstant().toEpochMilli(),
            ReminderRule.taskReminderAt(alarmTask, TEHRAN),
        )
        assertNull(ReminderRule.taskReminderAt(alarmTask.copy(alarm = false), TEHRAN))

        val alarmAnniversary = Anniversary(
            id = "alarm-anniversary",
            title = "ann",
            month = 9,
            day = 28,
            startYear = 1400,
            reminder = false,
            alarm = true,
        )
        val beforeDate = JalaliDate(1405, 9, 27).toGregorian()
        val now = ZonedDateTime.of(beforeDate, LocalTime.of(12, 0), TEHRAN).toInstant()
        val pending = ReminderRule.pendingReminders(
            PlannerData(anniversaries = listOf(alarmAnniversary)),
            now,
            TEHRAN,
        )
        assertEquals(1, pending.size)
        assertEquals(JalaliDate(1405, 9, 28).toGregorian(), pending.single().date)

        assertTrue(
            ReminderRule.pendingReminders(
                PlannerData(anniversaries = listOf(alarmAnniversary.copy(alarm = false))),
                now,
                TEHRAN,
            ).isEmpty(),
        )
    }

    @Test
    fun `anniversary reminder fires at nine in the morning on its next occurrence`() {
        val a = Anniversary(id = "a", title = "سالگرد", month = 9, day = 28, startYear = 1400)
        val data = PlannerData(anniversaries = listOf(a))

        // The day before the anniversary at noon: tomorrow 09:00.
        val beforeDate = JalaliDate(1405, 9, 27).toGregorian()
        val nowBefore = ZonedDateTime.of(beforeDate, LocalTime.of(12, 0), TEHRAN).toInstant()
        val expected = ZonedDateTime.of(JalaliDate(1405, 9, 28).toGregorian(), LocalTime.of(9, 0), TEHRAN)
            .toInstant().toEpochMilli()
        val pending = ReminderRule.pendingReminders(data, nowBefore, TEHRAN)
        assertEquals(1, pending.size)
        assertEquals(ReminderKind.ANNIVERSARY, pending[0].kind)
        assertEquals(expected, pending[0].triggerAt)
        assertEquals(JalaliDate(1405, 9, 28).toGregorian(), pending[0].date)

        // On the day at 08:30: today 09:00.
        val nowMorning = ZonedDateTime.of(JalaliDate(1405, 9, 28).toGregorian(), LocalTime.of(8, 30), TEHRAN).toInstant()
        assertEquals(expected, ReminderRule.pendingReminders(data, nowMorning, TEHRAN).single().triggerAt)

        // On the day at 09:00 sharp: already due, so the next year is armed.
        val nowNine = Instant.ofEpochMilli(expected)
        val nextYear = ReminderRule.pendingReminders(data, nowNine, TEHRAN).single()
        assertEquals(JalaliDate(1406, 9, 28).toGregorian(), nextYear.date)
    }

    @Test
    fun `monthly anniversary reminder fires every month at nine`() {
        val monthly = Anniversary(
            id = "m",
            title = "ماهگرد",
            month = 5,
            day = 15,
            startYear = 1405,
            recurrence = AnniversaryRecurrence.MONTHLY,
        )
        val data = PlannerData(anniversaries = listOf(monthly))

        // The day before the monthly occurrence: tomorrow 09:00.
        val before = JalaliDate(1405, 9, 14).toGregorian()
        val nowBefore = ZonedDateTime.of(before, LocalTime.of(12, 0), TEHRAN).toInstant()
        val first = ReminderRule.pendingReminders(data, nowBefore, TEHRAN).single()
        assertEquals(ReminderKind.ANNIVERSARY, first.kind)
        assertEquals(JalaliDate(1405, 9, 15).toGregorian(), first.date)
        val expected = ZonedDateTime.of(JalaliDate(1405, 9, 15).toGregorian(), LocalTime.of(9, 0), TEHRAN)
            .toInstant().toEpochMilli()
        assertEquals(expected, first.triggerAt)

        // After this month's occurrence, the next month's day is armed.
        val nowAfter = ZonedDateTime.of(JalaliDate(1405, 9, 15).toGregorian(), LocalTime.of(9, 30), TEHRAN).toInstant()
        val second = ReminderRule.pendingReminders(data, nowAfter, TEHRAN).single()
        assertEquals(JalaliDate(1405, 10, 15).toGregorian(), second.date)

        // After Esfand it rolls into Farvardin of the next year.
        val afterEsfand = ZonedDateTime.of(JalaliDate(1405, 12, 15).toGregorian(), LocalTime.of(10, 0), TEHRAN).toInstant()
        val third = ReminderRule.pendingReminders(data, afterEsfand, TEHRAN).single()
        assertEquals(JalaliDate(1406, 1, 15).toGregorian(), third.date)
    }

    @Test
    fun `anniversaries without a reminder are not scheduled`() {
        val a = Anniversary(id = "a", title = "سالگرد", month = 1, day = 1, startYear = 1400, reminder = false)
        val now = ZonedDateTime.of(2026, 12, 20, 12, 0, 0, 0, TEHRAN).toInstant()
        assertTrue(ReminderRule.pendingReminders(PlannerData(anniversaries = listOf(a)), now, TEHRAN).isEmpty())
    }

    @Test
    fun `pending reminders are sorted by trigger time`() {
        val now = ZonedDateTime.of(2026, 12, 20, 8, 0, 0, 0, TEHRAN).toInstant()
        val today = LocalDate.of(2026, 12, 20)
        val data = PlannerData(
            tasks = listOf(
                task("late", today.plusDays(2), LocalTime.of(10, 0)),
                task("early", today, LocalTime.of(9, 0)),
                task("mid", today.plusDays(1), LocalTime.of(8, 0)),
            ),
            anniversaries = listOf(
                Anniversary(id = "a", title = "a", month = 12, day = 29, startYear = 1400),
            ),
        )
        val pending = ReminderRule.pendingReminders(data, now, TEHRAN)
        assertEquals(listOf("early", "mid", "late", "a"), pending.map { it.itemId })
        assertEquals(pending.map { it.triggerAt }.sorted(), pending.map { it.triggerAt })
    }

    @Test
    fun `reminders honour the time zone they are computed in`() {
        val date = LocalDate.of(2026, 6, 1)
        val t = task("t", date, LocalTime.of(9, 0))
        val utc = ReminderRule.taskReminderAt(t, ZoneId.of("UTC"))!!
        val tehran = ReminderRule.taskReminderAt(t, TEHRAN)!!
        // Tehran is UTC+03:30, so 09:00 Tehran is 05:30 UTC: a different instant.
        assertEquals(3.5 * 60 * 60 * 1000, (utc - tehran).toDouble(), 0.0)
    }
}
