package ir.timeir.domain.health

import ir.timeir.domain.planner.PendingReminder
import ir.timeir.domain.planner.ReminderKind
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** A continuous stretch of logged period days (a single unlogged gap day is bridged). */
data class PeriodEpisode(val start: LocalDate, val end: LocalDate) {
    /** Length of the episode from its first to its last day, inclusive. */
    val days: Int get() = (ChronoUnit.DAYS.between(start, end) + 1).toInt()
}

/** Phases the tracker marks on calendars. */
enum class CyclePhase(val persianName: String) {
    PERIOD("پریود"),
    PREDICTED_PERIOD("پریود پیش‌بینی‌شده"),
    OVULATION("تخمک‌گذاری"),
    FERTILE("روزهای باروری"),
    PMS("پیش از قاعدگی (PMS)"),
}

/**
 * A predicted cycle window that begins at [periodStart].
 *
 * Ovulation is placed [CycleProfile.LUTEAL_PHASE] days before the *next*
 * period, the fertile window spans the days around ovulation and PMS is the
 * [CycleProfile.PMS_DAYS_BEFORE_PERIOD] days before the *next* period, i.e.
 * the end of this cycle.
 */
data class CycleWindow(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val ovulation: LocalDate,
    val fertileStart: LocalDate,
    val fertileEnd: LocalDate,
    val pmsStart: LocalDate,
    val pmsEnd: LocalDate,
)

/** Cycle statistics derived from the logged periods and the profile defaults. */
data class CycleStats(
    val averageCycleLength: Int,
    val averagePeriodLength: Int,
    /** Difference between the longest and shortest observed cycle (0 with fewer than two). */
    val cycleVariation: Int,
    /** Number of observed start-to-start intervals that were in the plausible range. */
    val observedCycles: Int,
    val episodes: Int,
    /** True when [averageCycleLength] comes from logged periods rather than the profile. */
    val usesObservedCycle: Boolean,
)

/**
 * Everything the UI and the reminders need to know about the user's cycle on
 * [today]. Produced by [CycleCalculator.analyze] so the calculations stay pure
 * and unit-testable.
 */
data class CycleInsights(
    val today: LocalDate,
    val stats: CycleStats,
    val episodes: List<PeriodEpisode>,
    val loggedPeriodDays: Set<LocalDate>,
    val windows: List<CycleWindow>,
    val lastPeriodStart: LocalDate?,
    val lastPeriodEnd: LocalDate?,
    /** 1-based day number inside the current cycle. */
    val currentCycleDay: Int?,
    /** Start of the next predicted period (may be in the past when the period is late). */
    val upcomingPeriodStart: LocalDate?,
    val upcomingPeriodEnd: LocalDate?,
    /** Negative once the predicted start has passed; use [isLate] and [lateDays] for display. */
    val daysUntilUpcomingPeriod: Long?,
    val isLate: Boolean,
    val lateDays: Long,
    val nextOvulation: LocalDate?,
    val nextFertileStart: LocalDate?,
    val nextFertileEnd: LocalDate?,
    val nextPmsStart: LocalDate?,
    val nextPmsEnd: LocalDate?,
    val todayPhases: Set<CyclePhase>,
) {
    val hasData: Boolean get() = episodes.isNotEmpty()

    /** The most relevant phase of today (logged period wins over predictions). */
    val primaryTodayPhase: CyclePhase? get() = primaryPhaseOn(today)

    /** The most relevant phase of [date], or null for an ordinary day. */
    fun primaryPhaseOn(date: LocalDate): CyclePhase? = PHASE_PRIORITY.firstOrNull { it in phasesOn(date) }

    /** The phases [date] belongs to; empty for an ordinary day. */
    fun phasesOn(date: LocalDate): Set<CyclePhase> {
        if (!hasData) return emptySet()
        val logged = date in loggedPeriodDays
        val result = LinkedHashSet<CyclePhase>()
        if (logged) result += CyclePhase.PERIOD
        for (window in windows) {
            if (!logged && date >= window.periodStart && date <= window.periodEnd) result += CyclePhase.PREDICTED_PERIOD
            if (date == window.ovulation) result += CyclePhase.OVULATION
            if (date >= window.fertileStart && date <= window.fertileEnd) result += CyclePhase.FERTILE
            if (date >= window.pmsStart && date <= window.pmsEnd) result += CyclePhase.PMS
        }
        return result
    }

    private companion object {
        val PHASE_PRIORITY = listOf(
            CyclePhase.PERIOD,
            CyclePhase.PREDICTED_PERIOD,
            CyclePhase.OVULATION,
            CyclePhase.FERTILE,
            CyclePhase.PMS,
        )
    }
}

/**
 * The period check-in of a day: [dayIndex] 0..2 counts the days from the
 * predicted [periodStart] (0 = the predicted start day itself).
 */
data class PeriodCheckIn(val periodStart: LocalDate, val dayIndex: Int)

/**
 * Pure cycle math: turns logged period days and the user's profile into
 * episodes, statistics, future predictions and reminder times.
 *
 * Predictions are estimates only (they are not a medical method): when at
 * least one complete cycle is observed its average length is used, otherwise
 * the profile's cycle length is used. Both are clamped to the supported range.
 */
object CycleCalculator {

    /** Local time at which cycle reminders fire. */
    const val REMINDER_HOUR = 9
    val REMINDER_TIME: LocalTime = LocalTime.of(REMINDER_HOUR, 0)

    /** The "did your period start?" check-in runs on this many days from the predicted start. */
    const val PERIOD_CHECK_DAYS = 3

    /** Stable item ids used by pending reminders and alarm request codes. */
    const val PMS_ITEM_ID = "cycle-pms"
    const val FERTILITY_ITEM_ID = "cycle-fertility"
    private const val PERIOD_CHECK_ITEM_PREFIX = "cycle-period-check-"

    /** Alarm item id of the period check-in of [date] (distinct per day). */
    fun periodCheckItemId(date: LocalDate): String = "$PERIOD_CHECK_ITEM_PREFIX$date"

    /** How far ahead predictions and reminders are generated (~3 years at 28 days). */
    private const val WINDOW_COUNT = 36

    /** Logged days separated by at most this many days belong to one period. */
    private const val MAX_GAP_DAYS = 2L

    /** Plausible cycle lengths; anything outside is ignored as a data glitch. */
    private const val MIN_OBSERVED_CYCLE = 15
    private const val MAX_OBSERVED_CYCLE = 60

    /** Only the most recent periods influence the averages. */
    private const val MAX_RECENT = 6

    /**
     * Groups period days into episodes. Days are sorted first; a difference of
     * one day (adjacent) or two days (one missed day in the middle) continues
     * the same episode, anything longer starts a new one.
     */
    fun episodes(periodDays: Collection<LocalDate>): List<PeriodEpisode> {
        val days = periodDays.distinct().sorted()
        if (days.isEmpty()) return emptyList()
        val result = ArrayList<PeriodEpisode>()
        var start = days.first()
        var previous = days.first()
        for (day in days.drop(1)) {
            if (ChronoUnit.DAYS.between(previous, day) <= MAX_GAP_DAYS) {
                previous = day
            } else {
                result += PeriodEpisode(start, previous)
                start = day
                previous = day
            }
        }
        result += PeriodEpisode(start, previous)
        return result
    }

    /**
     * Average cycle/period lengths. Cycle length is the mean of the latest
     * plausible start-to-start intervals; when there is none yet the profile
     * default is used. Period length is the mean of the completed episodes
     * (the latest episode is treated as possibly still ongoing), falling back
     * to the profile default when no period is known to be complete.
     */
    fun stats(episodes: List<PeriodEpisode>, profile: CycleProfile): CycleStats {
        val observed = episodes.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.start, b.start).toInt() }
            .filter { it in MIN_OBSERVED_CYCLE..MAX_OBSERVED_CYCLE }
        val recentCycles = observed.takeLast(MAX_RECENT)
        val usesObserved = recentCycles.isNotEmpty()
        val averageCycle = if (usesObserved) {
            recentCycles.average().roundToInt().coerceIn(CycleProfile.MIN_CYCLE_LENGTH, CycleProfile.MAX_CYCLE_LENGTH)
        } else {
            profile.cycleLength
        }
        val completedPeriods = episodes.dropLast(1).map { it.days }.filter { it > 0 }.takeLast(MAX_RECENT)
        val averagePeriod = if (completedPeriods.isNotEmpty()) {
            completedPeriods.average().roundToInt().coerceIn(CycleProfile.MIN_PERIOD_LENGTH, CycleProfile.MAX_PERIOD_LENGTH)
        } else {
            profile.periodLength
        }
        val variation = if (recentCycles.size >= 2) recentCycles.max() - recentCycles.min() else 0
        return CycleStats(
            averageCycleLength = averageCycle,
            averagePeriodLength = averagePeriod,
            cycleVariation = variation,
            observedCycles = recentCycles.size,
            episodes = episodes.size,
            usesObservedCycle = usesObserved,
        )
    }

    /**
     * Predicted windows for the cycle that starts at [lastStart] and the
     * following [WINDOW_COUNT] cycles. Window `k = 0` is the cycle whose
     * period was actually logged; windows `k >= 1` are predictions.
     */
    fun windows(lastStart: LocalDate, cycleLength: Int, periodLength: Int): List<CycleWindow> {
        val cycle = cycleLength.coerceIn(CycleProfile.MIN_CYCLE_LENGTH, CycleProfile.MAX_CYCLE_LENGTH).toLong()
        val period = periodLength.coerceIn(CycleProfile.MIN_PERIOD_LENGTH, CycleProfile.MAX_PERIOD_LENGTH).toLong()
        return (0..WINDOW_COUNT).map { k ->
            val start = lastStart.plusDays(cycle * k)
            val nextStart = start.plusDays(cycle)
            val end = start.plusDays(period - 1)
            // Everything in this window belongs to the cycle that begins with
            // the period at [start]: ovulation and the fertile window happen
            // mid-cycle, PMS is the stretch right before the *next* period.
            val ovulation = nextStart.minusDays(CycleProfile.LUTEAL_PHASE.toLong())
            val fertileStart = ovulation.minusDays(CycleProfile.FERTILE_DAYS_BEFORE_OVULATION.toLong())
            val fertileEnd = ovulation.plusDays(CycleProfile.FERTILE_DAYS_AFTER_OVULATION.toLong())
            CycleWindow(
                periodStart = start,
                periodEnd = end,
                ovulation = ovulation,
                fertileStart = fertileStart,
                fertileEnd = fertileEnd,
                pmsStart = nextStart.minusDays(CycleProfile.PMS_DAYS_BEFORE_PERIOD.toLong()),
                pmsEnd = nextStart.minusDays(1),
            )
        }
    }

    /** Computes the full cycle picture for [today]. */
    fun analyze(data: HealthData, today: LocalDate): CycleInsights {
        val logged = data.periodDays
        val episodes = episodes(logged)
        val stats = stats(episodes, data.profile)
        val last = episodes.lastOrNull()
            ?: return CycleInsights(
                today = today,
                stats = stats,
                episodes = emptyList(),
                loggedPeriodDays = logged,
                windows = emptyList(),
                lastPeriodStart = null,
                lastPeriodEnd = null,
                currentCycleDay = null,
                upcomingPeriodStart = null,
                upcomingPeriodEnd = null,
                daysUntilUpcomingPeriod = null,
                isLate = false,
                lateDays = 0,
                nextOvulation = null,
                nextFertileStart = null,
                nextFertileEnd = null,
                nextPmsStart = null,
                nextPmsEnd = null,
                todayPhases = emptySet(),
            )

        val windows = windows(last.start, stats.averageCycleLength, stats.averagePeriodLength)
        // The next expected period after the last logged one (window k = 1).
        // It stays the "next period" even after its date passes, so a late
        // period is reported as late until the user logs the new start.
        val upcoming = windows[1]
        val daysUntil = ChronoUnit.DAYS.between(today, upcoming.periodStart)
        val late = today > upcoming.periodStart
        val lateDays = if (late) ChronoUnit.DAYS.between(upcoming.periodStart, today) else 0L
        val currentCycleDay = (ChronoUnit.DAYS.between(last.start, today) + 1).coerceAtLeast(1).toInt()
        val fertile = windows.firstOrNull { it.fertileEnd >= today }
        val ovulation = windows.firstOrNull { it.ovulation >= today }
        val pms = windows.firstOrNull { it.pmsEnd >= today }

        val base = CycleInsights(
            today = today,
            stats = stats,
            episodes = episodes,
            loggedPeriodDays = logged,
            windows = windows,
            lastPeriodStart = last.start,
            lastPeriodEnd = last.end,
            currentCycleDay = currentCycleDay,
            upcomingPeriodStart = upcoming.periodStart,
            upcomingPeriodEnd = upcoming.periodEnd,
            daysUntilUpcomingPeriod = daysUntil,
            isLate = late,
            lateDays = lateDays,
            nextOvulation = ovulation?.ovulation,
            nextFertileStart = fertile?.fertileStart,
            nextFertileEnd = fertile?.fertileEnd,
            nextPmsStart = pms?.pmsStart,
            nextPmsEnd = pms?.pmsEnd,
            todayPhases = emptySet(),
        )
        return base.copy(todayPhases = base.phasesOn(today))
    }

    /**
     * Whether [date] is one of the three period check-in days that follow the
     * predicted next period start, returning which one (day 0, 1 or 2).
     * Answers "No" already recorded for the date count as "not a check-in day"
     * unless [ignoreDeclines] is true. Logging a new period on or after the
     * predicted start moves the prediction, so old days stop matching.
     */
    fun periodCheckInOn(data: HealthData, date: LocalDate, ignoreDeclines: Boolean = false): PeriodCheckIn? {
        val insights = analyze(data, date)
        val start = insights.upcomingPeriodStart ?: return null
        val index = ChronoUnit.DAYS.between(start, date)
        if (index !in 0 until PERIOD_CHECK_DAYS) return null
        if (!ignoreDeclines && data.hasDeclinedPeriodCheck(date)) return null
        return PeriodCheckIn(start, index.toInt())
    }

    /**
     * Reminders strictly after [now], at [REMINDER_TIME] in [zone]:
     *  - PERIOD: the "did your period start?" check-in on the predicted start
     *    day and the two days after it (one reminder per day, skipped for days
     *    already answered "No" or that already passed),
     *  - PMS: the first day of the PMS window before the next period,
     *  - FERTILITY: the first day of the next fertile window.
     * Returns an empty list when no period has been logged yet or all three
     * kinds are disabled.
     */
    fun upcomingReminders(
        data: HealthData,
        now: Instant,
        zone: ZoneId,
        periodReminder: Boolean = true,
        pmsReminder: Boolean = true,
        fertilityReminder: Boolean = true,
    ): List<PendingReminder> {
        if (!periodReminder && !pmsReminder && !fertilityReminder) return emptyList()
        val insights = analyze(data, now.atZone(zone).toLocalDate())
        if (insights.lastPeriodStart == null) return emptyList()
        val nowMillis = now.toEpochMilli()
        fun triggerAt(date: LocalDate): Long =
            ZonedDateTime.of(date, REMINDER_TIME, zone).toInstant().toEpochMilli()

        val result = ArrayList<PendingReminder>(5)
        if (periodReminder) {
            val start = insights.upcomingPeriodStart ?: return emptyList()
            for (offset in 0 until PERIOD_CHECK_DAYS) {
                val day = start.plusDays(offset.toLong())
                if (data.hasDeclinedPeriodCheck(day)) continue
                val trigger = triggerAt(day)
                if (trigger > nowMillis) {
                    result += PendingReminder(ReminderKind.PERIOD, periodCheckItemId(day), "", trigger, day)
                }
            }
        }
        if (pmsReminder) {
            val window = insights.windows.firstOrNull { triggerAt(it.pmsStart) > nowMillis }
            if (window != null) {
                result += PendingReminder(ReminderKind.PMS, PMS_ITEM_ID, "", triggerAt(window.pmsStart), window.pmsStart)
            }
        }
        if (fertilityReminder) {
            val window = insights.windows.firstOrNull { triggerAt(it.fertileStart) > nowMillis }
            if (window != null) {
                result += PendingReminder(
                    ReminderKind.FERTILITY,
                    FERTILITY_ITEM_ID,
                    "",
                    triggerAt(window.fertileStart),
                    window.fertileStart,
                )
            }
        }
        return result
    }

    /**
     * Whether [date] is a predicted reminder day of [kind] for the current
     * data. Used by the delivery step to reject stale alarms whose predictions
     * changed after they were scheduled (e.g. the user logged a new period).
     */
    fun isReminderDay(data: HealthData, kind: ReminderKind, date: LocalDate): Boolean {
        val insights = analyze(data, date)
        val lastStart = insights.lastPeriodStart ?: return false
        return when (kind) {
            ReminderKind.PERIOD -> periodCheckInOn(data, date) != null
            ReminderKind.PMS -> insights.windows.any { it.pmsStart >= lastStart && it.pmsStart == date }
            ReminderKind.FERTILITY -> insights.windows.any { it.fertileStart >= lastStart && it.fertileStart == date }
            else -> false
        }
    }
}
