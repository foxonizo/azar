package ir.timeir.domain.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PrayerScheduleTest {

    private val zone = ZoneId.of("Asia/Tehran")

    private fun at(date: String, time: String): ZonedDateTime =
        ZonedDateTime.of(LocalDate.parse(date), java.time.LocalTime.parse(time), zone)

    private fun day(date: String, vararg pairs: Pair<PrayerType, String>): DailyPrayerTimes =
        DailyPrayerTimes(
            date = LocalDate.parse(date),
            zoneId = zone,
            times = pairs.associate { (type, time) -> type to at(date, time) },
        )

    private val today = day(
        "2026-12-13",
        PrayerType.FAJR to "05:10",
        PrayerType.SUNRISE to "06:42",
        PrayerType.DHUHR to "11:52",
        PrayerType.ASR to "14:35",
        PrayerType.SUNSET to "16:51",
        PrayerType.MAGHRIB to "17:12",
        PrayerType.ISHA to "18:40",
        PrayerType.MIDNIGHT to "23:15",
    )

    private val tomorrow = day(
        "2026-12-14",
        PrayerType.FAJR to "05:11",
        PrayerType.SUNRISE to "06:43",
        PrayerType.DHUHR to "11:52",
        PrayerType.ASR to "14:35",
        PrayerType.SUNSET to "16:51",
        PrayerType.MAGHRIB to "17:12",
        PrayerType.ISHA to "18:40",
        PrayerType.MIDNIGHT to "23:15",
    )

    @Test
    fun `next trigger is the immediately following enabled prayer`() {
        val all = PrayerType.entries.toSet()
        val now = at("2026-12-13", "12:00")
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, all)!!
        assertEquals(PrayerType.ASR, next.type)
        assertEquals(at("2026-12-13", "14:35"), next.time)
    }

    @Test
    fun `next trigger crosses midnight into tomorrow`() {
        val all = PrayerType.entries.toSet()
        val now = at("2026-12-13", "23:30")
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, all)!!
        assertEquals(PrayerType.FAJR, next.type)
        assertEquals(at("2026-12-14", "05:11"), next.time)
    }

    @Test
    fun `disabled prayers are skipped`() {
        val onlyFajr = setOf(PrayerType.FAJR)
        val now = at("2026-12-13", "00:00")
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, onlyFajr)!!
        assertEquals(PrayerType.FAJR, next.type)
        assertEquals(at("2026-12-13", "05:10"), next.time)
    }

    @Test
    fun `returns null when nothing enabled`() {
        val now = at("2026-12-13", "00:00")
        assertNull(PrayerSchedule.nextTrigger(now, today, tomorrow, emptySet()))
    }

    @Test
    fun `upcoming returns all future enabled prayers in order`() {
        val fajrAndMaghrib = setOf(PrayerType.FAJR, PrayerType.MAGHRIB)
        val now = at("2026-12-13", "06:00")
        val upcoming = PrayerSchedule.upcoming(now, today, tomorrow, fajrAndMaghrib)
        assertEquals(
            listOf(PrayerType.MAGHRIB, PrayerType.FAJR, PrayerType.MAGHRIB), // today maghrib, then tomorrow fajr + maghrib
            upcoming.map { it.type },
        )
    }
}
