package ir.timeir.data

import ir.timeir.domain.city.City
import ir.timeir.domain.prayer.AdhanPrayerTimesCalculator
import ir.timeir.domain.prayer.GeoCoordinates
import ir.timeir.domain.prayer.PrayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/**
 * The provider is what the screens, the notification and the alarm scheduler all
 * share, so its parameters and ordering are verified here.
 */
class PrayerTimesProviderTest {

    private val provider = PrayerTimesProvider(AdhanPrayerTimesCalculator())

    private val tehran = City(
        id = "tehran",
        name = "تهران",
        province = "تهران",
        coordinates = GeoCoordinates(35.6892, 51.3890),
        timezone = ZoneId.of("Asia/Tehran"),
    )

    @Test
    fun `settings map onto the Tehran calculation parameters`() {
        val parameters = provider.parameters(AppSettings())
        assertEquals(17.7, parameters.fajrAngle, 1e-9)
        assertEquals(14.0, parameters.ishaAngle, 1e-9)
        assertEquals(4.5, parameters.maghribAngle, 1e-9)
    }

    @Test
    fun `todays times are in chronological order`() {
        val (today, tomorrow) = provider.todayAndTomorrow(tehran, provider.parameters(AppSettings()))
        val ordered = today.ordered.map { it.type }

        val expected = listOf(
            PrayerType.FAJR,
            PrayerType.SUNRISE,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.SUNSET,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
            PrayerType.MIDNIGHT,
        )
        assertEquals(expected, ordered)
        assertTrue("tomorrow must be after today", tomorrow.times.values.min() > today.times.values.max())
    }

    @Test
    fun `every prayer time is in the city timezone`() {
        val (today, _) = provider.todayAndTomorrow(tehran, provider.parameters(AppSettings()))
        assertNotNull(today.times[PrayerType.FAJR])
        assertTrue(today.times.values.all { it.zone == tehran.timezone })
    }

    @Test
    fun `an explicit date is used instead of the system clock`() {
        // Passing a fixed date makes the prayer times deterministic and proves
        // that the screens can roll over at midnight without a restart.
        val requested = java.time.LocalDate.of(2026, 3, 21)
        val (today, tomorrow) = provider.todayAndTomorrow(tehran, provider.parameters(AppSettings()), requested)

        assertEquals(requested, today.date)
        assertEquals(requested.plusDays(1), tomorrow.date)
        assertTrue(today.times.values.all { it.toLocalDate() == requested })
    }

    @Test
    fun `offsets shift the reported time`() {
        val base = provider.parameters(AppSettings())
        val shifted = base.copy(offsets = base.offsets.copy(fajr = 5))
        val (today, _) = provider.todayAndTomorrow(tehran, shifted)
        val (baseline, _) = provider.todayAndTomorrow(tehran, base)
        val diff = java.time.Duration.between(
            baseline.times.getValue(PrayerType.FAJR),
            today.times.getValue(PrayerType.FAJR),
        ).toMinutes()
        assertEquals(5L, diff)
    }
}
