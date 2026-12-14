package ir.timeir.notification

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
        val azan = manager.getNotificationChannel(NotificationChannels.AZAN)
        val date = manager.getNotificationChannel(NotificationChannels.DATE)

        assertNotNull(azan)
        assertNotNull(date)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, azan.importance)
        assertEquals(NotificationManager.IMPORTANCE_LOW, date.importance)
        // The azan channel must not use the system sound: audio is played by the service.
        assertEquals(null, azan.sound)
    }

    @Test
    fun `posting is refused while the notification permission is denied`() {
        // Robolectric denies POST_NOTIFICATIONS by default on API 33+.
        assertFalse(NotificationChannels.canPost(context))
    }
}
