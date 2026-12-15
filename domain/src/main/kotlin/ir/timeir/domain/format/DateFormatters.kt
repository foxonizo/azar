package ir.timeir.domain.format

import ir.timeir.domain.calendar.HijriDate
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.calendar.Weekday
import java.time.LocalDate

/**
 * Persian names for the three calendars. Kept separate from the calendar math
 * so the arithmetic stays locale-independent.
 */
object CalendarNames {

    val jalaliMonths: List<String> = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    val gregorianMonths: List<String> = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر",
    )

    val hijriMonths: List<String> = listOf(
        "محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی", "جمادی‌الاول", "جمادی‌الثانی",
        "رجب", "شعبان", "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه",
    )
}

/**
 * Central formatters for dates and times. Every function returns Persian digits
 * and Persian names regardless of the device locale.
 */
object DateFormatters {

    /** "۲۲ آذر ۱۴۰۵" */
    fun jalali(date: JalaliDate): String =
        "${PersianDigits.toPersian(date.day)} ${CalendarNames.jalaliMonths[date.month - 1]} ${PersianDigits.toPersian(date.year)}"

    /** "۲۲ آذر" */
    fun jalaliDayMonth(date: JalaliDate): String =
        "${PersianDigits.toPersian(date.day)} ${CalendarNames.jalaliMonths[date.month - 1]}"

    /** "یکشنبه ۲۲ آذر ۱۴۰۵" */
    fun jalaliWithWeekday(date: JalaliDate): String =
        "${date.weekday.persianName} ${jalali(date)}"

    /** "۱۳ دسامبر ۲۰۲۶" */
    fun gregorian(date: LocalDate): String =
        "${PersianDigits.toPersian(date.dayOfMonth)} ${CalendarNames.gregorianMonths[date.monthValue - 1]} ${PersianDigits.toPersian(date.year)}"

    /** "یکشنبه ۱۳ دسامبر ۲۰۲۶" */
    fun gregorianWithWeekday(date: LocalDate): String =
        "${Weekday.fromDayOfWeek(date.dayOfWeek).persianName} ${gregorian(date)}"

    /** "۱ شوال ۱۴۴۷" */
    fun hijri(date: HijriDate): String =
        "${PersianDigits.toPersian(date.day)} ${CalendarNames.hijriMonths[date.month - 1]} ${PersianDigits.toPersian(date.year)}"

    /** "۰۵:۳۰" — 24-hour time with Persian digits, zero-padded. */
    fun time(hour: Int, minute: Int): String {
        val h = hour.toString().padStart(2, '0')
        val m = minute.toString().padStart(2, '0')
        return "${PersianDigits.toPersian(h)}:${PersianDigits.toPersian(m)}"
    }

}
