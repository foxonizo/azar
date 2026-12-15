package ir.timeir.domain.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerTypeTest {

    @Test
    fun `azan is called at five of the eight times`() {
        assertEquals(
            setOf(
                PrayerType.FAJR,
                PrayerType.DHUHR,
                PrayerType.ASR,
                PrayerType.MAGHRIB,
                PrayerType.ISHA,
            ),
            PrayerType.AZAN_TYPES,
        )
    }

    @Test
    fun `sunrise, sunset and midnight never play an azan`() {
        assertFalse(PrayerType.SUNRISE.isAzan)
        assertFalse(PrayerType.SUNSET.isAzan)
        assertFalse(PrayerType.MIDNIGHT.isAzan)
        assertTrue(PrayerType.MAGHRIB.isAzan)
    }
}
