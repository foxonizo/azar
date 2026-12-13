package ir.timeir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import ir.timeir.data.AppSettings
import ir.timeir.di.appContainer
import ir.timeir.ui.navigation.TimeIrNavHost
import ir.timeir.ui.onboarding.OnboardingScreen
import ir.timeir.ui.theme.ThemeMode
import ir.timeir.ui.theme.TimeIrTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TimeIrApp).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            TimeIrTheme(darkTheme = darkTheme) {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val container = appContainer()
    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())

    if (!settings.onboardingCompleted) {
        OnboardingScreen()
    } else {
        TimeIrNavHost()
    }
}
