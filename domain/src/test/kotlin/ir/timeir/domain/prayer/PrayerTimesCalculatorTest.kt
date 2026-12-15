package ir.timeir.domain.prayer

import ir.timeir.domain.format.DateFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

class PrayerTimesCalculatorTest {

    private val calculator = AdhanPrayerTimesCalculator()
    private val tehran = GeoCoordinates(35.6892, 51.3890)
    private val tehranZone = ZoneId.of("Asia/Tehran")

    private fun compute(date: LocalDate, coordinates: GeoCoordinates = tehran): DailyPrayerTimes =
        calculator.calculate(date, tehranZone, coordinates, PrayerParameters())

    @Test
    fun `computes all eight prayer times for Tehran`() {
        val day = compute(LocalDate.of(2026, 3, 21))
        assertEquals(PrayerType.entries.toSet(), day.times.keys)
        for (t in PrayerType.entries) assertNotNull("$t missing", day.timeFor(t))
    }

    @Test
    fun `prayer times are in chronological order`() {
        val day = compute(LocalDate.of(2026, 3, 21))
        val ordered = day.ordered
        val expectedOrder = listOf(
            PrayerType.FAJR, PrayerType.SUNRISE, PrayerType.DHUHR, PrayerType.ASR,
            PrayerType.SUNSET, PrayerType.MAGHRIB, PrayerType.ISHA, PrayerType.MIDNIGHT,
        )
        assertEquals(expectedOrder, ordered.map { it.type })
    }

    @Test
    fun `maghrib is a few minutes after sunset (Tehran 4_5 degrees)`() {
        val day = compute(LocalDate.of(2026, 3, 21))
        val sunset = day.timeFor(PrayerType.SUNSET)!!
        val maghrib = day.timeFor(PrayerType.MAGHRIB)!!
        val gap = Duration.between(sunset, maghrib).toMinutes()
        assertTrue("maghrib-sunset gap $gap min should be in [10, 30]", gap in 10..30)
    }

    @Test
    fun `midnight is halfway between sunset and next fajr`() {
        val today = compute(LocalDate.of(2026, 3, 21))
        val tomorrow = compute(LocalDate.of(2026, 3, 22))
        val sunset = today.timeFor(PrayerType.SUNSET)!!
        val nextFajr = tomorrow.timeFor(PrayerType.FAJR)!!
        val expectedMidnight = sunset.plus(Duration.between(sunset, nextFajr).dividedBy(2))
        val actualMidnight = today.timeFor(PrayerType.MIDNIGHT)!!
        val diffSeconds = Math.abs(Duration.between(expectedMidnight, actualMidnight).seconds)
        assertTrue("midnight off by $diffSeconds s", diffSeconds <= 60)
    }

    @Test
    fun `per-prayer offsets shift only their own prayer`() {
        val base = compute(LocalDate.of(2026, 3, 21))
        val params = PrayerParameters(offsets = PrayerOffsets(fajr = 5, maghrib = -3))
        val shifted = calculator.calculate(LocalDate.of(2026, 3, 21), tehranZone, tehran, params)

        assertEquals(
            base.timeFor(PrayerType.FAJR)!!.plusMinutes(5),
            shifted.timeFor(PrayerType.FAJR)!!,
        )
        assertEquals(
            base.timeFor(PrayerType.MAGHRIB)!!.minusMinutes(3),
            shifted.timeFor(PrayerType.MAGHRIB)!!,
        )
        // Dhuhr is unchanged.
        assertEquals(base.timeFor(PrayerType.DHUHR), shifted.timeFor(PrayerType.DHUHR))
    }

    @Test
    fun `asr juristic school changes asr only`() {
        val shafi = compute(LocalDate.of(2026, 6, 21))
        val hanafi = calculator.calculate(
            LocalDate.of(2026, 6, 21), tehranZone, tehran,
            PrayerParameters(asrJuristic = AsrJuristic.HANAFI),
        )
        assertTrue(hanafi.timeFor(PrayerType.ASR)!!.isAfter(shafi.timeFor(PrayerType.ASR)))
        assertEquals(shafi.timeFor(PrayerType.DHUHR), hanafi.timeFor(PrayerType.DHUHR))
    }

    @Test
    fun `works for multiple cities`() {
        for (coords in listOf(
            tehran,
            GeoCoordinates(36.2605, 59.6168), // Mashhad
            GeoCoordinates(29.5918, 52.5837), // Shiraz
            GeoCoordinates(38.0962, 46.2738), // Tabriz
            GeoCoordinates(25.2919, 60.6430), // Chabahar
        )) {
            val day = compute(LocalDate.of(2026, 3, 21), coords)
            assertEquals(PrayerType.entries.toSet(), day.times.keys)
        }
    }

    @Test
    fun `report Tehran prayer times for the reference date`() {
        // Printed so the computed values are visible in the build output and
        // can be compared against published tables.
        val day = compute(LocalDate.of(2026, 3, 21))
        val zone = tehranZone
        val msg = StringBuilder("Tehran 2026-03-21 (1 Farvardin 1405) prayer times:\n")
        for (pt in day.ordered) {
            val t = pt.time
            msg.append("  %-10s  %02d:%02d  (%s)\n".format(
                pt.type.name,
                t.hour, t.minute,
                DateFormatters.time(t.hour, t.minute),
            ))
        }
        println(msg)
    }
}
