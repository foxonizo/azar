package ir.timeir.widget

import android.content.Context
import ir.timeir.TimeIrApp
import ir.timeir.data.AppSettings
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.calendar.Weekday
import ir.timeir.domain.prayer.DailyPrayerTimes
import ir.timeir.domain.prayer.PrayerSchedule
import ir.timeir.domain.prayer.PrayerTime
import ir.timeir.domain.prayer.PrayerType
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime

/** Shared suspend data provider used by the Glance widgets. */
object WidgetData {

    data class Today(
        val jalali: JalaliDate,
        val gregorian: LocalDate,
        val hijriYear: Int,
        val hijriMonth: Int,
        val hijriDay: Int,
    )

    suspend fun today(): Today {
        val jalali = JalaliDate.fromGregorian(LocalDate.now())
        val hijri = HijriCalendar.fromGregorian(jalali.toGregorian())
        return Today(jalali, jalali.toGregorian(), hijri.year, hijri.month, hijri.day)
    }

    suspend fun nextPrayer(context: Context): Pair<PrayerType, ZonedDateTime>? {
        val container = (context.applicationContext as TimeIrApp).container
        val settings = container.settingsRepository.settings.first()
        val city = container.citiesRepository.findById(settings.cityId) ?: return null
        val parameters = container.prayerTimesProvider.parameters(settings)
        val (today, tomorrow) = container.prayerTimesProvider.todayAndTomorrow(city, parameters)
        val now = ZonedDateTime.now(city.timezone)
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, PrayerType.entries.toSet()) ?: return null
        return next.type to next.time
    }

    suspend fun monthGrid(year: Int, month: Int): MonthGrid {
        val firstDay = JalaliDate(year, month, 1)
        val daysInMonth = firstDay.monthLength
        // Saturday-first index of the first day of the month (0..6).
        val leadingBlanks = firstDay.weekday.ordinal
        return MonthGrid(year, month, leadingBlanks, daysInMonth)
    }
}

data class MonthGrid(
    val year: Int,
    val month: Int,
    val leadingBlanks: Int,
    val daysInMonth: Int,
)
