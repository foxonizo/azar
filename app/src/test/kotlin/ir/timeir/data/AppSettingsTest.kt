package ir.timeir.data

import ir.timeir.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Defaults that decide what a fresh install does. */
class AppSettingsTest {

    private val defaults = AppSettings()

    @Test
    fun `fresh install follows the system theme, shows the date and is not onboarded`() {
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertTrue(defaults.dateNotificationEnabled)
        assertFalse(defaults.onboardingCompleted)
        // Prayer times are on by default; the women's health feature is opt-in.
        assertTrue(defaults.prayerTimesEnabled)
        assertEquals("tehran", defaults.prayerCityId)
        assertFalse(defaults.womenHealthEnabled)
        assertTrue(defaults.periodReminderEnabled)
        assertTrue(defaults.pmsReminderEnabled)
        assertTrue(defaults.fertilityReminderEnabled)
        assertTrue(defaults.workLogReminderEnabled)
        assertEquals("", defaults.alarmSoundUri)
        assertEquals(1f, defaults.alarmVolume, 0.0001f)
        assertEquals("", defaults.journalPin)
        assertEquals(1f, defaults.fontScale, 0.0001f)
        assertFalse(defaults.highContrast)
        assertEquals(0.82f, defaults.calendarWidgetAlpha, 0.0001f)
    }

    @Test
    fun `settings are copied independently and preserve their values`() {
        val changed = AppSettings(
            themeMode = ThemeMode.DARK,
            dateNotificationEnabled = false,
            onboardingCompleted = true,
        )
        assertEquals(ThemeMode.DARK, changed.themeMode)
        assertFalse(changed.dateNotificationEnabled)
        assertTrue(changed.onboardingCompleted)
        // The defaults were not affected.
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
    }
}
