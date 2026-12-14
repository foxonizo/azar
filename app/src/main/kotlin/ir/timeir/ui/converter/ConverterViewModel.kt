package ir.timeir.ui.converter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.HijriDate
import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import java.time.LocalDate

/** Which calendar the converter is editing. */
enum class CalendarKind { JALALI, GREGORIAN, HIJRI }

/** The three equivalent dates for a single anchor day. */
data class ConversionResult(
    val jalali: JalaliDate,
    val gregorian: LocalDate,
    val hijri: HijriDate,
)

/**
 * Holds the date being edited in whichever calendar is selected and converts it
 * to the other two. Year/month/day always belong to [source], so switching the
 * source re-reads the same physical day in the new calendar.
 */
class ConverterViewModel : ViewModel() {

    var source by mutableStateOf(CalendarKind.JALALI)
        private set
    var year by mutableIntStateOf(0)
        private set
    var month by mutableIntStateOf(0)
        private set
    var day by mutableIntStateOf(0)
        private set

    init {
        val today = LocalDate.now()
        apply(CalendarKind.JALALI, resultFor(today))
    }

    /** Switches the edited calendar while keeping the same physical day. */
    fun selectSource(kind: CalendarKind) {
        if (kind == source) return
        val current = result() ?: return
        source = kind
        apply(kind, current)
    }

    fun updateYear(value: Int) {
        year = value.coerceIn(minYear(), maxYear())
        normalize()
    }

    fun updateMonth(value: Int) {
        month = value.coerceIn(1, 12)
        normalize()
    }

    fun updateDay(value: Int) {
        day = value.coerceAtLeast(1)
        normalize()
    }

    /** Current equivalent dates, or null if the edited date is invalid. */
    fun result(): ConversionResult? = anchorDate()?.let(::resultFor)

    /** Maximum day for the current source year/month (for the day picker). */
    fun maxDay(): Int = try {
        when (source) {
            CalendarKind.JALALI -> JalaliCalendar.monthLength(year, month)
            CalendarKind.GREGORIAN -> LocalDate.of(year, month, 1).lengthOfMonth()
            CalendarKind.HIJRI -> HijriCalendar.monthLength(year, month)
        }
    } catch (e: Exception) {
        30
    }

    private fun resultFor(date: LocalDate): ConversionResult =
        ConversionResult(JalaliDate.fromGregorian(date), date, HijriCalendar.fromGregorian(date))

    private fun anchorDate(): LocalDate? = try {
        when (source) {
            CalendarKind.JALALI -> JalaliDate(year, month, day).toGregorian()
            CalendarKind.GREGORIAN -> LocalDate.of(year, month, day)
            CalendarKind.HIJRI -> HijriCalendar.toGregorian(HijriDate(year, month, day))
        }
    } catch (e: Exception) {
        null
    }

    private fun normalize() {
        month = month.coerceIn(1, 12)
        day = day.coerceIn(1, maxDay())
    }

    private fun apply(kind: CalendarKind, result: ConversionResult) {
        when (kind) {
            CalendarKind.JALALI -> {
                year = result.jalali.year
                month = result.jalali.month
                day = result.jalali.day
            }

            CalendarKind.GREGORIAN -> {
                year = result.gregorian.year
                month = result.gregorian.monthValue
                day = result.gregorian.dayOfMonth
            }

            CalendarKind.HIJRI -> {
                year = result.hijri.year
                month = result.hijri.month
                day = result.hijri.day
            }
        }
    }

    /** Keeps the editable range within the years the bundled data covers. */
    private fun minYear(): Int = when (source) {
        CalendarKind.JALALI -> 1300
        CalendarKind.GREGORIAN -> 1921
        CalendarKind.HIJRI -> 1300
    }

    private fun maxYear(): Int = when (source) {
        CalendarKind.JALALI -> 1500
        CalendarKind.GREGORIAN -> 2121
        CalendarKind.HIJRI -> 1500
    }
}
