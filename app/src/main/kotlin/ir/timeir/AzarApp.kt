package ir.timeir

import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import ir.timeir.di.AppContainer
import ir.timeir.notification.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AzarApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        pinPersianLocale()
        container = AppContainer(this)
        NotificationChannels.ensure(this)
        appScope.launch {
            // On launch, make sure alarms, the date notification and the
            // widgets all reflect the current settings and date.
            container.refreshDerivedState()
        }
        // Parse the bundled events catalog off the main thread so the first
        // frame never pays for the JSON read; the resolved year is cached.
        appScope.launch(Dispatchers.IO) {
            runCatching { container.eventsRepository.preload() }
        }
    }

    /**
     * The product is Persian-only. Android 13+ lets an app choose its own locale,
     * which makes system-drawn surfaces (Glance widgets and notifications) lay
     * out RTL even on a device whose system language is not Persian. Compose UI
     * is RTL regardless because the theme forces it; on Android 12 and older the
     * widgets follow the system locale.
     */
    private fun pinPersianLocale() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = getSystemService(LocaleManager::class.java) ?: return
        if (!manager.applicationLocales.isEmpty) return
        runCatching { manager.applicationLocales = LocaleList.forLanguageTags("fa") }
    }
}
