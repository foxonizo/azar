package ir.timeir

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import ir.timeir.data.AppSettings
import ir.timeir.di.appContainer
import ir.timeir.ui.navigation.TimeIrNavHost
import ir.timeir.ui.onboarding.OnboardingScreen
import ir.timeir.ui.theme.ThemeMode
import ir.timeir.ui.theme.TimeIrTheme
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    /** A day requested by a notification tap; consumed by the nav host. */
    private val openDate = mutableStateOf<LocalDate?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openDate.value = intent.openDateOrNull()
        val container = (application as TimeIrApp).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            TimeIrTheme(darkTheme = darkTheme) {
                AppRoot(
                    openDate = openDate.value,
                    onOpenDateConsumed = { openDate.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openDate.value = intent.openDateOrNull() ?: openDate.value
    }

    private fun Intent.openDateOrNull(): LocalDate? =
        getStringExtra(EXTRA_OPEN_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    companion object {
        /** ISO local date (yyyy-MM-dd) of the planner day to open. */
        const val EXTRA_OPEN_DATE = "ir.timeir.extra.OPEN_DATE"
    }
}

@Composable
private fun AppRoot(openDate: LocalDate?, onOpenDateConsumed: () -> Unit) {
    val container = appContainer()
    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())

    if (!settings.onboardingCompleted) {
        OnboardingScreen()
    } else {
        TimeIrNavHost(openDate = openDate, onOpenDateConsumed = onOpenDateConsumed)
    }
}
