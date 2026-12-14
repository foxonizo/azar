package ir.timeir.data

import ir.timeir.domain.prayer.AsrJuristic
import ir.timeir.domain.prayer.PrayerCalculationMethod
import ir.timeir.domain.prayer.PrayerType
import ir.timeir.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Defaults that decide what a fresh install does (Tehran, three azan prayers on). */
class AppSettingsTest {

    private val defaults = AppSettings()

    @Test
    fun `fresh install uses the Tehran method and Tehran city`() {
        assertEquals(PrayerCalculationMethod.TEHRAN, defaults.calculationMethod)
        assertEquals("tehran", defaults.cityId)
        assertEquals(AsrJuristic.SHAFI, defaults.asrJuristic)
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertTrue(defaults.dateNotificationEnabled)
        assertFalse(defaults.onboardingCompleted)
    }

    @Test
    fun `tehran parameters match the Institute of Geophysics method`() {
        val parameters = defaults.calculationMethod.toParameters(defaults.asrJuristic, defaults.prayerSettings.offsets)
        assertEquals(17.7, parameters.fajrAngle, 1e-9)
        assertEquals(14.0, parameters.ishaAngle, 1e-9)
        assertEquals(4.5, parameters.maghribAngle, 1e-9)
        assertEquals(AsrJuristic.SHAFI, parameters.asrJuristic)
    }

    @Test
    fun `only the three azan prayers are enabled by default`() {
        val settings = defaults.prayerSettings
        assertEquals(
            setOf(PrayerType.FAJR, PrayerType.DHUHR, PrayerType.MAGHRIB),
            PrayerSettings.DEFAULT_ENABLED,
        )
        for (type in PrayerType.entries) {
            assertEquals(type in PrayerSettings.DEFAULT_ENABLED, settings.isEnabled(type))
            assertEquals(SoundChoice.AZAN, settings.soundFor(type))
            assertEquals(100, settings.volumeFor(type))
            assertEquals(0, settings.offsetFor(type))
        }
    }

    @Test
    fun `missing stored values fall back to sensible defaults`() {
        val empty = PrayerSettings(
            enabled = emptyMap(),
            sound = emptyMap(),
            offsets = ir.timeir.domain.prayer.PrayerOffsets(),
            volumePercent = emptyMap(),
        )
        // ASR is not part of DEFAULT_ENABLED, so it stays off even with no entry.
        assertFalse(empty.isEnabled(PrayerType.ASR))
        assertTrue(empty.isEnabled(PrayerType.FAJR))
        assertEquals(SoundChoice.AZAN, empty.soundFor(PrayerType.ISHA))
        assertEquals(100, empty.volumeFor(PrayerType.ISHA))
    }
}
