package ir.azar.notification

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class NotificationChannelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `creating channels is idempotent and uses the expected importance`() {
        NotificationChannels.ensure(context)
        NotificationChannels.ensure(context)

        val manager = context.getSystemService(NotificationManager::class.java)
        val reminders = manager.getNotificationChannel(NotificationChannels.REMINDERS)
        val date = manager.getNotificationChannel(NotificationChannels.DATE)
        val health = manager.getNotificationChannel(NotificationChannels.HEALTH)

        assertNotNull(reminders)
        assertNotNull(date)
        assertNotNull(health)
        val alarms = manager.getNotificationChannel(NotificationChannels.ALARMS)
        assertNotNull("ringing alarms must have their own channel", alarms)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, reminders.importance)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, alarms!!.importance)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, date.importance)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, health.importance)
        assertNotNull(health.name)
        // The date notification is silent and ongoing; it must not make a sound.
        assertEquals(null, date.sound)
        // Ringing alarms are played by AlarmPlayer, so their card channel is silent too.
        assertEquals(null, alarms.sound)
        assertEquals(false, date.canShowBadge())
    }

    @Test
    fun `posting is refused while the notification permission is denied`() {
        // Robolectric denies POST_NOTIFICATIONS by default on API 33+.
        assertFalse(NotificationChannels.canPost(context))
    }
}
