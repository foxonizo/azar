package ir.timeir.domain.event

import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.HijriDate
import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves [EventRule]s onto the Jalali calendar for any year.
 *
 * - JALALI rules are fixed to their native (month, day) every year.
 * - GREGORIAN rules are fixed to their Gregorian (month, day) and converted to
 *   the Jalali date that falls in the target year.
 * - HIJRI (lunar) rules are fixed to their Hijri (month, day). For the data's
 *   source year the event is placed exactly where the source data says; for
 *   other years it is converted via [HijriCalendar] and marked unverified, since
 *   Iran's moon sighting can shift lunar dates by one day.
 */
class EventResolver(
    private val rules: List<EventRule>,
    private val sourceYear: Int,
) {
    /**
     * Resolved events per Jalali year. Resolving a year is the expensive part
     * (iterating all rules and converting lunar/Gregorian dates), so it is done
     * once per year and shared by every date/month lookup. Thread-safe because
     * the calendar, widgets and notification update on different dispatchers.
     */
    private val yearCache = ConcurrentHashMap<Int, Map<JalaliDate, List<EventOccurrence>>>()

    /** All events that occur on [date], ordered by (holiday first, then id). */
    fun occurrencesForDate(date: JalaliDate): List<EventOccurrence> =
        occurrencesForYear(date.year)[date].orEmpty()

    /**
     * Maps every Jalali date in [year] that has at least one event to its
     * occurrences. The result is cached for later calls.
     */
    fun occurrencesForYear(year: Int): Map<JalaliDate, List<EventOccurrence>> =
        yearCache.computeIfAbsent(year) { computeYear(it) }

    /** The cached events of [year], or null when [year] was not resolved yet. */
    fun cachedYear(year: Int): Map<JalaliDate, List<EventOccurrence>>? = yearCache[year]

    private fun computeYear(year: Int): Map<JalaliDate, List<EventOccurrence>> {
        val map = HashMap<JalaliDate, MutableList<EventOccurrence>>()
        for (rule in rules) {
            if (!rule.isRecurring && year != sourceYear) continue
            val resolved = resolve(rule, year) ?: continue
            val date = JalaliDate(year, resolved.month, resolved.day)
            map.getOrPut(date) { ArrayList() } += EventOccurrence(rule, date, verified = isVerified(rule, year))
        }
        return map.mapValues { (_, list) ->
            list.sortedWith(compareByDescending<EventOccurrence> { it.rule.isHoliday }.thenBy { it.rule.id })
        }
    }

    /** The Jalali (month, day) a rule lands on in [year], or null. */
    private fun resolve(rule: EventRule, year: Int): MonthDay? = when (rule.calendar) {
        EventCalendar.JALALI -> MonthDay(rule.nativeMonth, rule.nativeDay)
        EventCalendar.GREGORIAN -> resolveGregorian(rule.nativeMonth, rule.nativeDay, year)
        EventCalendar.HIJRI -> resolveHijri(rule, year)
    }

    private fun resolveGregorian(month: Int, day: Int, year: Int): MonthDay? {
        for (gYear in intArrayOf(year + 621, year + 622)) {
            val gregorian = localDateOrNull(gYear, month, day) ?: continue
            val jalali = JalaliCalendar.fromGregorian(gregorian)
            if (jalali.year == year) return MonthDay(jalali.month, jalali.day)
        }
        return null
    }

    private fun resolveHijri(rule: EventRule, year: Int): MonthDay? {
        if (year == sourceYear) {
            return MonthDay(rule.sourceJalaliMonth, rule.sourceJalaliDay)
        }
        val firstHijriYear = HijriCalendar.fromGregorian(JalaliDate(year, 1, 1).toGregorian()).year
        val lastDay = JalaliCalendar.monthLength(year, 12)
        val lastHijriYear = HijriCalendar.fromGregorian(JalaliDate(year, 12, lastDay).toGregorian()).year
        for (hYear in firstHijriYear..lastHijriYear) {
            val hijriDate = HijriDate(hYear, rule.nativeMonth, rule.nativeDay)
            val gregorian = hijriToLocalDateOrNull(hijriDate) ?: continue
            val jalali = JalaliCalendar.fromGregorian(gregorian)
            if (jalali.year == year) return MonthDay(jalali.month, jalali.day)
        }
        return null
    }

    private fun isVerified(rule: EventRule, year: Int): Boolean = when (rule.calendar) {
        EventCalendar.JALALI, EventCalendar.GREGORIAN -> true
        EventCalendar.HIJRI -> year == sourceYear
    }

    private fun localDateOrNull(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (e: Exception) {
            null
        }

    private fun hijriToLocalDateOrNull(hijri: HijriDate): LocalDate? =
        try {
            HijriCalendar.toGregorian(hijri)
        } catch (e: Exception) {
            null
        }

    private data class MonthDay(val month: Int, val day: Int)
}
