package ir.timeir.domain.health

import ir.timeir.domain.planner.ReminderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class CycleCalculatorTest {

    private val zone = ZoneId.of("Asia/Tehran")

    private fun day(month: Int, dayOfMonth: Int): LocalDate = LocalDate.of(2026, month, dayOfMonth)

    private fun at(date: LocalDate, hour: Int = 9, minute: Int = 0): Long =
        ZonedDateTime.of(date, java.time.LocalTime.of(hour, minute), zone).toInstant().toEpochMilli()

    private fun dataWith(vararg dayNumbers: Int, cycle: Int = 28, period: Int = 5): HealthData =
        HealthData(
            profile = CycleProfile(cycle, period),
            logs = dayNumbers.map { HealthLog(day(3, it), flow = FlowLevel.MEDIUM) },
        )

    @Test
    fun `episodes group adjacent and gap days and split at longer gaps`() {
        val days = listOf(day(3, 1), day(3, 2), day(3, 3), day(3, 5), day(3, 29), day(3, 30))
        val episodes = CycleCalculator.episodes(days)
        assertEquals(2, episodes.size)
        assertEquals(PeriodEpisode(day(3, 1), day(3, 5)), episodes[0])
        assertEquals(5, episodes[0].days)
        assertEquals(PeriodEpisode(day(3, 29), day(3, 30)), episodes[1])
        assertEquals(2, episodes[1].days)
    }

    @Test
    fun `episodes are empty for no period days and ignore duplicates and order`() {
        assertTrue(CycleCalculator.episodes(emptyList()).isEmpty())
        val episodes = CycleCalculator.episodes(listOf(day(3, 2), day(3, 1), day(3, 2)))
        assertEquals(listOf(PeriodEpisode(day(3, 1), day(3, 2))), episodes)
    }

    @Test
    fun `stats fall back to the profile before any cycle is observed`() {
        val stats = CycleCalculator.stats(emptyList(), CycleProfile(cycleLength = 30, periodLength = 6))
        assertEquals(30, stats.averageCycleLength)
        assertEquals(6, stats.averagePeriodLength)
        assertFalse(stats.usesObservedCycle)
        assertEquals(0, stats.observedCycles)
        assertEquals(0, stats.cycleVariation)

        // One episode gives no start-to-start cycle and no completed period yet.
        val single = CycleCalculator.stats(listOf(PeriodEpisode(day(3, 1), day(3, 4))), CycleProfile(30, 6))
        assertEquals(30, single.averageCycleLength)
        assertFalse(single.usesObservedCycle)
        assertEquals(6, single.averagePeriodLength)

        // With two episodes the earlier one is complete: its length is used.
        val two = CycleCalculator.stats(
            listOf(PeriodEpisode(day(2, 1), day(2, 7)), PeriodEpisode(day(3, 1), day(3, 1))),
            CycleProfile(28, 5),
        )
        assertEquals(28, two.averageCycleLength)
        assertEquals(7, two.averagePeriodLength)
        assertTrue(two.usesObservedCycle)
    }

    @Test
    fun `stats average observed cycles and ignore implausible lengths`() {
        val episodes = listOf(
            PeriodEpisode(day(1, 1), day(1, 5)),
            PeriodEpisode(day(1, 31), day(2, 3)),
            PeriodEpisode(day(2, 28), day(3, 4)),
        )
        // Start-to-start intervals: 30 and 28 days; period lengths 5, 4, 5.
        val stats = CycleCalculator.stats(episodes, CycleProfile(28, 5))
        assertEquals(29, stats.averageCycleLength)
        assertEquals(5, stats.averagePeriodLength)
        assertEquals(2, stats.cycleVariation)
        assertEquals(2, stats.observedCycles)
        assertEquals(3, stats.episodes)
        assertTrue(stats.usesObservedCycle)

        // A 10-day interval is not a plausible cycle and is skipped.
        val withOutlier = listOf(
            PeriodEpisode(day(1, 1), day(1, 4)),
            PeriodEpisode(day(1, 11), day(1, 14)),
            PeriodEpisode(day(2, 10), day(2, 13)),
        )
        val outlierStats = CycleCalculator.stats(withOutlier, CycleProfile(28, 5))
        assertEquals(30, outlierStats.averageCycleLength)
        assertEquals(1, outlierStats.observedCycles)
        assertTrue(outlierStats.usesObservedCycle)
    }

    @Test
    fun `windows place ovulation, fertility and PMS relative to the next period`() {
        val start = day(3, 1)
        val windows = CycleCalculator.windows(start, cycleLength = 28, periodLength = 5)
        val current = windows[0]
        assertEquals(start, current.periodStart)
        assertEquals(day(3, 5), current.periodEnd)
        // The current cycle: ovulation 14 days before the next period (29 March).
        assertEquals(day(3, 15), current.ovulation)
        assertEquals(current.ovulation, day(3, 29).minusDays(14))
        // Fertile window: five days before ovulation through one day after.
        assertEquals(day(3, 10), current.fertileStart)
        assertEquals(day(3, 16), current.fertileEnd)
        // PMS: five days before the next period up to the day before it.
        assertEquals(day(3, 24), current.pmsStart)
        assertEquals(day(3, 28), current.pmsEnd)

        val next = windows[1]
        assertEquals(day(3, 29), next.periodStart)
        assertEquals(day(4, 2), next.periodEnd)
        // The next cycle's own ovulation, fertility and PMS windows.
        assertEquals(day(4, 12), next.ovulation)
        assertEquals(day(4, 7), next.fertileStart)
        assertEquals(day(4, 13), next.fertileEnd)
        assertEquals(day(4, 21), next.pmsStart)
        assertEquals(day(4, 25), next.pmsEnd)
    }

    @Test
    fun `analyze predicts the next phases from a single logged period`() {
        val data = dataWith(1) // only 1 March logged, defaults 28/5
        val insights = CycleCalculator.analyze(data, today = day(3, 8))

        assertTrue(insights.hasData)
        assertEquals(day(3, 1), insights.lastPeriodStart)
        assertEquals(8, insights.currentCycleDay)
        assertEquals(day(3, 29), insights.upcomingPeriodStart)
        assertEquals(day(4, 2), insights.upcomingPeriodEnd)
        assertEquals(21L, insights.daysUntilUpcomingPeriod)
        assertFalse(insights.isLate)
        assertEquals(0L, insights.lateDays)
        assertEquals(day(3, 15), insights.nextOvulation)
        assertEquals(day(3, 10), insights.nextFertileStart)
        assertEquals(day(3, 16), insights.nextFertileEnd)
        assertEquals(day(3, 24), insights.nextPmsStart)
        assertEquals(day(3, 28), insights.nextPmsEnd)
        assertTrue("8 March is an ordinary day", insights.todayPhases.isEmpty())
        assertNull(insights.primaryTodayPhase)

        // Fertile window, ovulation day, PMS and the predicted period are marked.
        assertEquals(CyclePhase.FERTILE, CycleCalculator.analyze(data, day(3, 12)).primaryTodayPhase)
        assertTrue(CycleCalculator.analyze(data, day(3, 15)).todayPhases.containsAll(
            setOf(CyclePhase.OVULATION, CyclePhase.FERTILE),
        ))
        assertEquals(CyclePhase.PMS, CycleCalculator.analyze(data, day(3, 24)).primaryTodayPhase)
        assertEquals(CyclePhase.PREDICTED_PERIOD, CycleCalculator.analyze(data, day(3, 29)).primaryTodayPhase)
    }

    @Test
    fun `logged period days win over predicted marks and future days stay predicted`() {
        val data = HealthData(
            profile = CycleProfile(28, 5),
            logs = listOf(
                HealthLog(day(3, 1), flow = FlowLevel.MEDIUM),
                HealthLog(day(3, 2), flow = FlowLevel.LIGHT),
                HealthLog(day(3, 3), flow = FlowLevel.HEAVY),
                HealthLog(day(3, 10), flow = FlowLevel.NONE, symptoms = listOf(Symptom.CRAMPS)),
            ),
        )
        val insights = CycleCalculator.analyze(data, today = day(3, 2))
        assertEquals(setOf(CyclePhase.PERIOD), insights.todayPhases)
        assertEquals(CyclePhase.PERIOD, insights.primaryTodayPhase)
        assertEquals(setOf(CyclePhase.PERIOD), insights.phasesOn(day(3, 1)))
        // Day 4 was not logged but lies inside the predicted 5-day period.
        assertEquals(setOf(CyclePhase.PREDICTED_PERIOD), insights.phasesOn(day(3, 4)))
        // A day with only symptoms is not a period day.
        assertFalse(day(3, 10) in insights.loggedPeriodDays)
        // Today is inside the logged period, so it is not "late".
        assertFalse(insights.isLate)
    }

    @Test
    fun `a predicted start that has passed is reported as late`() {
        val data = dataWith(1)
        val onDueDate = CycleCalculator.analyze(data, today = day(3, 29))
        assertFalse(onDueDate.isLate)
        assertEquals(0L, onDueDate.daysUntilUpcomingPeriod)

        val late = CycleCalculator.analyze(data, today = day(3, 31))
        assertTrue(late.isLate)
        assertEquals(2L, late.lateDays)
        assertEquals(day(3, 29), late.upcomingPeriodStart)
        // The PMS of the following cycle is the next one, not the ongoing late window.
        assertEquals(day(4, 21), late.nextPmsStart)
        assertEquals(day(4, 25), late.nextPmsEnd)

        // Even after the predicted period's days have passed, it is still the
        // expected period and the delay keeps counting until a new one is logged.
        val veryLate = CycleCalculator.analyze(data, today = day(4, 10))
        assertTrue(veryLate.isLate)
        assertEquals(12L, veryLate.lateDays)
        assertEquals(day(3, 29), veryLate.upcomingPeriodStart)
        val started = CycleCalculator.analyze(
            data.withLog(HealthLog(day(4, 10), flow = FlowLevel.MEDIUM)),
            today = day(4, 10),
        )
        assertFalse(started.isLate)
        assertEquals(CyclePhase.PERIOD, started.primaryTodayPhase)
    }

    @Test
    fun `a newly logged period moves the predictions forward`() {
        val before = dataWith(1)
        assertTrue(CycleCalculator.isReminderDay(before, ReminderKind.PERIOD, day(3, 29)))

        // The next period actually started on 20 March; the old 29 March check-in is stale.
        val after = before.withLog(HealthLog(day(3, 20), flow = FlowLevel.MEDIUM))
        assertFalse(CycleCalculator.isReminderDay(after, ReminderKind.PERIOD, day(3, 29)))
        assertNull(CycleCalculator.periodCheckInOn(after, day(3, 30)))
        val insights = CycleCalculator.analyze(after, today = day(3, 21))
        assertEquals(day(3, 20), insights.lastPeriodStart)
        // 1 March -> 20 March is a 19-day cycle, which is used as the observed average.
        assertEquals(19, insights.stats.averageCycleLength)
        assertEquals(day(4, 8), insights.upcomingPeriodStart)
        assertTrue(CycleCalculator.isReminderDay(after, ReminderKind.PERIOD, day(4, 8)))
        assertTrue(CycleCalculator.isReminderDay(after, ReminderKind.PERIOD, day(4, 10)))
        assertFalse(CycleCalculator.isReminderDay(after, ReminderKind.PERIOD, day(4, 11)))
    }

    @Test
    fun `period check-in runs for three days, skips declined days and re-anchors after a new period`() {
        val data = dataWith(1) // next period starts on 29 March
        val now = ZonedDateTime.of(day(3, 8), java.time.LocalTime.NOON, zone).toInstant()
        val checks = CycleCalculator.upcomingReminders(
            data, now, zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
        )
        assertEquals(listOf(day(3, 29), day(3, 30), day(3, 31)), checks.map { it.date })
        checks.forEach { reminder ->
            assertEquals(ReminderKind.PERIOD, reminder.kind)
            assertEquals(CycleCalculator.periodCheckItemId(reminder.date), reminder.itemId)
            assertEquals(at(reminder.date), reminder.triggerAt)
        }
        // All three items are distinct so the scheduler arms three separate alarms.
        assertEquals(3, checks.map { it.itemId }.toSet().size)

        // Answering "No" on 29 March removes only that day from the check-ins.
        val declined = data.withPeriodCheckDecline(day(3, 29))
        assertEquals(
            listOf(day(3, 30), day(3, 31)),
            CycleCalculator.upcomingReminders(
                declined, now, zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
            ).map { it.date },
        )
        // On the second day after 09:00 only the remaining third day stays armed.
        val onSecondDay = ZonedDateTime.of(day(3, 30), java.time.LocalTime.of(10, 0), zone).toInstant()
        assertEquals(
            listOf(day(3, 31)),
            CycleCalculator.upcomingReminders(
                data, onSecondDay, zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
            ).map { it.date },
        )
        // After the third day there are no more check-ins for this prediction.
        val afterThirdDay = ZonedDateTime.of(day(4, 1), java.time.LocalTime.NOON, zone).toInstant()
        assertTrue(
            CycleCalculator.upcomingReminders(
                data, afterThirdDay, zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
            ).isEmpty(),
        )

        // Logging the period on the predicted start (the "Yes" answer) starts a
        // new cycle from 29 March, so the next check-ins are in the new cycle.
        val started = data.withLog(HealthLog(day(3, 29), flow = FlowLevel.MEDIUM))
        val nextChecks = CycleCalculator.upcomingReminders(
            started, now, zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
        )
        assertEquals(listOf(day(4, 26), day(4, 27), day(4, 28)), nextChecks.map { it.date })
        val insights = CycleCalculator.analyze(started, today = day(3, 29))
        assertEquals(day(3, 29), insights.lastPeriodStart)
        assertEquals(1, insights.currentCycleDay)
        assertEquals(day(4, 26), insights.upcomingPeriodStart)
    }

    @Test
    fun `upcoming reminders fire at nine in the morning on the right predicted days`() {
        val data = dataWith(1, cycle = 28, period = 5)
        val now = ZonedDateTime.of(day(3, 8), java.time.LocalTime.NOON, zone).toInstant()

        val reminders = CycleCalculator.upcomingReminders(data, now, zone)
        // Three period check-in days (29, 30, 31 March) + one PMS + one fertility reminder.
        assertEquals(5, reminders.size)

        val periods = reminders.filter { it.kind == ReminderKind.PERIOD }
        assertEquals(listOf(day(3, 29), day(3, 30), day(3, 31)), periods.map { it.date })
        periods.forEach { reminder ->
            assertEquals(at(reminder.date), reminder.triggerAt)
            assertEquals(CycleCalculator.REMINDER_HOUR, Instant.ofEpochMilli(reminder.triggerAt).atZone(zone).hour)
        }

        val pms = reminders.single { it.kind == ReminderKind.PMS }
        assertEquals(day(3, 24), pms.date)
        assertEquals(at(day(3, 24)), pms.triggerAt)

        val fertility = reminders.single { it.kind == ReminderKind.FERTILITY }
        assertEquals(day(3, 10), fertility.date)
        assertEquals(at(day(3, 10)), fertility.triggerAt)

        // All reminders are strictly in the future and every alarm has its own item id.
        assertTrue(reminders.all { it.triggerAt > now.toEpochMilli() })
        assertEquals(reminders.size, reminders.map { it.itemId }.toSet().size)
    }

    @Test
    fun `reminders skip events already passed today and roll to the next cycle`() {
        val data = dataWith(1, cycle = 28, period = 5)
        // 24 March 10:00: the PMS window started at 09:00 and is in the past.
        val now = ZonedDateTime.of(day(3, 24), java.time.LocalTime.of(10, 0), zone).toInstant()
        val reminders = CycleCalculator.upcomingReminders(data, now, zone)

        // Period check-ins are still 29, 30 and 31 March.
        assertEquals(
            listOf(day(3, 29), day(3, 30), day(3, 31)),
            reminders.filter { it.kind == ReminderKind.PERIOD }.map { it.date },
        )
        // PMS moves to the next cycle (period on 26 April, PMS starts 21 April).
        assertEquals(day(4, 21), reminders.single { it.kind == ReminderKind.PMS }.date)
        // Fertility also moved past its window to the next cycle.
        assertEquals(day(4, 7), reminders.single { it.kind == ReminderKind.FERTILITY }.date)
    }

    @Test
    fun `disabled reminder kinds and empty data produce no reminders`() {
        val now = ZonedDateTime.of(day(3, 8), java.time.LocalTime.NOON, zone).toInstant()
        assertTrue(CycleCalculator.upcomingReminders(HealthData(), now, zone).isEmpty())
        val data = dataWith(1)
        assertTrue(
            CycleCalculator.upcomingReminders(
                data, now, zone, periodReminder = false, pmsReminder = false, fertilityReminder = false,
            ).isEmpty(),
        )
        val onlyPeriod = CycleCalculator.upcomingReminders(
            data, now, zone, periodReminder = true, pmsReminder = false, fertilityReminder = false,
        )
        assertEquals(3, onlyPeriod.size)
        assertTrue(onlyPeriod.all { it.kind == ReminderKind.PERIOD })
    }

    @Test
    fun `reminder day validation accepts only predicted days of the kind`() {
        val data = dataWith(1) // next period starts 29 March
        assertTrue(CycleCalculator.isReminderDay(data, ReminderKind.PERIOD, day(3, 29)))
        assertTrue(CycleCalculator.isReminderDay(data, ReminderKind.PERIOD, day(3, 30)))
        assertTrue(CycleCalculator.isReminderDay(data, ReminderKind.PERIOD, day(3, 31)))
        assertFalse(CycleCalculator.isReminderDay(data, ReminderKind.PERIOD, day(3, 28)))
        assertFalse(CycleCalculator.isReminderDay(data, ReminderKind.PERIOD, day(4, 1)))
        assertTrue(CycleCalculator.isReminderDay(data, ReminderKind.PMS, day(3, 24)))
        assertFalse(CycleCalculator.isReminderDay(data, ReminderKind.PMS, day(3, 23)))
        assertTrue(CycleCalculator.isReminderDay(data, ReminderKind.FERTILITY, day(3, 10)))
        assertFalse(CycleCalculator.isReminderDay(data, ReminderKind.FERTILITY, day(3, 11)))
        assertFalse(CycleCalculator.isReminderDay(HealthData(), ReminderKind.PERIOD, day(3, 29)))
        assertFalse(CycleCalculator.isReminderDay(data, ReminderKind.TASK, day(3, 29)))

        // Day indexes of the three check-in days.
        assertEquals(PeriodCheckIn(day(3, 29), 0), CycleCalculator.periodCheckInOn(data, day(3, 29)))
        assertEquals(PeriodCheckIn(day(3, 29), 1), CycleCalculator.periodCheckInOn(data, day(3, 30)))
        assertEquals(PeriodCheckIn(day(3, 29), 2), CycleCalculator.periodCheckInOn(data, day(3, 31)))
        assertNull(CycleCalculator.periodCheckInOn(data, day(3, 28)))
        assertNull(CycleCalculator.periodCheckInOn(data, day(4, 1)))
        assertNull(CycleCalculator.periodCheckInOn(HealthData(), day(3, 29)))

        // A declined day is not a check-in day unless declines are ignored.
        val declined = data.withPeriodCheckDecline(day(3, 30))
        assertNull(CycleCalculator.periodCheckInOn(declined, day(3, 30)))
        assertEquals(
            PeriodCheckIn(day(3, 29), 1),
            CycleCalculator.periodCheckInOn(declined, day(3, 30), ignoreDeclines = true),
        )
        assertFalse(CycleCalculator.isReminderDay(declined, ReminderKind.PERIOD, day(3, 30)))
        assertTrue(CycleCalculator.isReminderDay(declined, ReminderKind.PERIOD, day(3, 31)))

        // A logged period on the predicted start makes the old check-in days stale.
        val started = data.withLog(HealthLog(day(3, 29), flow = FlowLevel.MEDIUM))
        assertNull(CycleCalculator.periodCheckInOn(started, day(3, 29)))
        assertNull(CycleCalculator.periodCheckInOn(started, day(3, 30)))
        assertFalse(CycleCalculator.isReminderDay(started, ReminderKind.PERIOD, day(3, 30)))
        assertTrue(CycleCalculator.isReminderDay(started, ReminderKind.PERIOD, day(4, 26)))
    }

    @Test
    fun `health log emptiness and replacement are handled by the data model`() {
        val empty = HealthLog(day(3, 1))
        assertTrue(empty.isEmpty)
        assertFalse(HealthLog(day(3, 1), flow = FlowLevel.SPOTTING).isEmpty)
        assertFalse(HealthLog(day(3, 1), mood = Mood.CALM).isEmpty)
        assertFalse(HealthLog(day(3, 1), symptoms = listOf(Symptom.HEADACHE)).isEmpty)
        assertFalse(HealthLog(day(3, 1), note = "یادداشت").isEmpty)

        var data = HealthData()
        data = data.withLog(HealthLog(day(3, 5), flow = FlowLevel.LIGHT))
        data = data.withLog(HealthLog(day(3, 1), flow = FlowLevel.HEAVY, note = "  شروع  "))
        assertEquals(listOf(day(3, 1), day(3, 5)), data.logs.map { it.date })
        assertEquals("شروع", data.logOn(day(3, 1))?.note)
        // Logging an empty entry for an existing day removes it.
        data = data.withLog(HealthLog(day(3, 5)))
        assertEquals(listOf(day(3, 1)), data.logs.map { it.date })
        data = data.withoutLog(day(3, 1))
        assertTrue(data.logs.isEmpty())
    }

    @Test
    fun `profile clamps out-of-range values`() {
        assertEquals(CycleProfile(18, 2), CycleProfile.clamped(2, 0))
        assertEquals(CycleProfile(45, 10), CycleProfile.clamped(90, 30))
        assertEquals(CycleProfile(28, 5), CycleProfile.clamped(28, 5))
    }
}
