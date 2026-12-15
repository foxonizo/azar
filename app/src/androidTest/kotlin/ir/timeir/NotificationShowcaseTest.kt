package ir.timeir

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.timeir.notification.NotificationChannels
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not an assertion-heavy test: it enables and posts the ongoing date
 * notification and leaves it on screen so it can be inspected with adb
 * (`cmd statusbar expand-notifications`, `screencap`, `dumpsys notification`).
 * Run it after [ScreenshotTest], whose demo data gives the expanded view some
 * content to show.
 */
@RunWith(AndroidJUnit4::class)
class NotificationShowcaseTest {

    @Test
    fun postDateNotificationForVisualInspection() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val container = (context as TimeIrApp).container
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
                .close()
            delay(400)
        }
        NotificationChannels.ensure(context)
        context.getSystemService(NotificationManager::class.java).cancelAll()
        container.settingsRepository.setOnboardingCompleted()
        container.settingsRepository.setDateNotificationEnabled(true)
        container.dateNotification.update()
        delay(600)
        assertTrue(
            "date notification should be visible",
            context.getSystemService(NotificationManager::class.java).activeNotifications.isNotEmpty(),
        )
    }
}
