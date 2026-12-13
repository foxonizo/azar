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
        loadFrom(JalaliDate.fromGregorian(LocalDate.now()))
    }

    fun setSource(kind: CalendarKind) {
        if (kind == source) return
        val current = result() ?: return
        source = kind
        load(when (kind) {
            CalendarKind.JALALI -> current.jalali
            CalendarKind.GREGORIAN -> current.gregorian
            CalendarKind.HIJRI -> current.hijri
        })
    }

    fun setYear(value: Int) { year = value; normalize() }
    fun setMonth(value: Int) { month = value.coerceIn(1, 12); normalize() }
    fun setDay(value: Int) { day = value.coerceAtLeast(1); normalize() }

    /** Current equivalent dates, or null if the edited date is invalid. */
    fun result(): ConversionResult? {
        val localDate = anchorDate() ?: return null
        return ConversionResult(
            jalali = JalaliDate.fromGregorian(localDate),
            gregorian = localDate,
            hijri = HijriCalendar.fromGregorian(localDate),
        )
    }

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

    private fun load(date: Any) {
        when (date) {
            is JalaliDate -> loadFrom(date)
            is LocalDate -> loadFrom(JalaliDate.fromGregorian(date))
            is HijriDate -> loadFrom(JalaliDate.fromGregorian(HijriCalendar.toGregorian(date)))
        }
    }

    private fun loadFrom(jalali: JalaliDate) {
        year = jalali.year
        month = jalali.month
        day = jalali.day
    }
}
