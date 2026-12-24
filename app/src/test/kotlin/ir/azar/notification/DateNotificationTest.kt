package ir.azar.notification

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.azar.AzarApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = AzarApp::class)
class DateNotificationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val app: AzarApp get() = context as AzarApp

    @Test
    fun `ongoing date card is high priority and restores itself when dismissed`() {
        val notification = app.container.dateNotification.placeholder()

        assertTrue("card must be ongoing", notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue("card must survive clear all", notification.flags and Notification.FLAG_NO_CLEAR != 0)
        assertTrue("card must be silent", notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertEquals(Notification.PRIORITY_MAX, notification.priority)
        assertEquals(NotificationChannels.DATE, notification.channelId)
        assertNotNull("swiping the card away must restore it", notification.deleteIntent)
        assertFalse(
            "the ranking timestamp must stay hidden",
            notification.extras.getBoolean(Notification.EXTRA_SHOW_WHEN, true),
        )
        assertTrue("the ranking timestamp must be fresh", notification.`when` > 0L)
    }
}
