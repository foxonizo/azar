package ir.timeir

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import ir.timeir.di.appContainer
import ir.timeir.notification.AlarmPlayer
import ir.timeir.notification.DateNotificationService
import ir.timeir.ui.navigation.AzarNavHost
import ir.timeir.ui.onboarding.OnboardingScreen
import ir.timeir.ui.splash.SPLASH_MIN_MS
import ir.timeir.ui.splash.SplashScreen
import ir.timeir.ui.theme.ThemeMode
import ir.timeir.ui.theme.AzarTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    /** A day requested by a notification tap; consumed by the nav host. */
    private val openDate = mutableStateOf<LocalDate?>(null)

    /** Whether the requested day should open as the summary instead of the board. */
    private val openSummary = mutableStateOf(false)

    /** Set when a women's health notification is tapped. */
    private val openHealth = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openDate.value = intent.openDateOrNull()
        openSummary.value = intent.getBooleanExtra(EXTRA_OPEN_SUMMARY, false)
        openHealth.value = intent.getBooleanExtra(EXTRA_OPEN_HEALTH, false)
        if (openDate.value != null || openSummary.value || openHealth.value) {
            AlarmPlayer.stop()
        }
        val container = (application as AzarApp).container

        // The date notification is owned by a foreground service so it survives
        // dismissal from the recent-tasks list. Keep the service in sync with
        // the setting; starting it from a visible activity is always allowed.
        lifecycleScope.launch {
            container.settingsRepository.settings.collectLatest { settings ->
                if (settings.dateNotificationEnabled) {
                    DateNotificationService.start(this@MainActivity)
                } else {
                    DateNotificationService.stop(this@MainActivity)
                    container.dateNotification.cancel()
                }
            }
        }

        setContent {
            // `null` until DataStore emits the persisted settings, so returning
            // users never see the onboarding/permission page flash on launch.
            val settings by container.settingsRepository.settings.collectAsState(initial = null)
            val darkTheme = when (settings?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AzarTheme(
                darkTheme = darkTheme,
                highContrast = settings?.highContrast ?: false,
                fontScale = settings?.fontScale ?: 1f,
            ) {
                AppRoot(
                    openDate = openDate.value,
                    openSummary = openSummary.value,
                    openHealth = openHealth.value,
                    onOpenDateConsumed = {
                        openDate.value = null
                        openSummary.value = false
                        openHealth.value = false
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // A restart after the service was reclaimed re-posts the notification
        // immediately instead of waiting for the next setting emission.
        lifecycleScope.launch {
            val container = (application as AzarApp).container
            val enabled = container.settingsRepository.settings.first().dateNotificationEnabled
            if (enabled) DateNotificationService.start(this@MainActivity)
        }
    }

    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openDate.value = intent.openDateOrNull() ?: openDate.value
        openSummary.value = intent.getBooleanExtra(EXTRA_OPEN_SUMMARY, false)
        openHealth.value = intent.getBooleanExtra(EXTRA_OPEN_HEALTH, false)
    }

    private fun Intent.openDateOrNull(): LocalDate? =
        getStringExtra(EXTRA_OPEN_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    companion object {
        /** ISO local date (yyyy-MM-dd) of the planner day to open. */
        const val EXTRA_OPEN_DATE = "ir.timeir.extra.OPEN_DATE"

        /** When true, [EXTRA_OPEN_DATE] opens the day summary instead of the board. */
        const val EXTRA_OPEN_SUMMARY = "ir.timeir.extra.OPEN_SUMMARY"

        /** When true, the app opens on the women's health screen. */
        const val EXTRA_OPEN_HEALTH = "ir.timeir.extra.OPEN_HEALTH"
    }
}

@Composable
private fun AppRoot(
    openDate: LocalDate?,
    openSummary: Boolean,
    openHealth: Boolean,
    onOpenDateConsumed: () -> Unit,
) {
    val container = appContainer()
    val settings by container.settingsRepository.settings.collectAsState(initial = null)
    val current = settings
    var minSplashDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPLASH_MIN_MS)
        minSplashDone = true
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when {
            current == null || !minSplashDone -> SplashScreen()
            !current.onboardingCompleted -> OnboardingScreen()
            else -> AzarNavHost(
                openDate = openDate,
                openSummary = openSummary,
                openHealth = openHealth,
                onOpenDateConsumed = onOpenDateConsumed,
            )
        }
    }
}
