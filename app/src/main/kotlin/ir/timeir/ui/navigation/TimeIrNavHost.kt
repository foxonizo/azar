package ir.timeir.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ir.timeir.R
import ir.timeir.ui.calendar.CalendarScreen
import ir.timeir.ui.converter.ConverterScreen
import ir.timeir.ui.prayer.CityPickerScreen
import ir.timeir.ui.prayer.PrayerScreen
import ir.timeir.ui.settings.SettingsScreen

private enum class Destination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    CALENDAR("calendar", R.string.nav_calendar, Icons.Filled.CalendarMonth),
    PRAYER("prayer", R.string.nav_prayer, Icons.Filled.Schedule),
    CONVERTER("converter", R.string.nav_converter, Icons.Filled.SwapHoriz),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings),
}

@Composable
fun TimeIrNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isMainRoute = Destination.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (isMainRoute) {
                NavigationBar {
                    Destination.entries.forEach { dest ->
                        val label = stringResource(dest.labelRes)
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = label) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destination.CALENDAR.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Destination.CALENDAR.route) { CalendarScreen() }
            composable(Destination.PRAYER.route) {
                PrayerScreen(onCityClick = { navController.navigate("city_picker") })
            }
            composable(Destination.CONVERTER.route) { ConverterScreen() }
            composable(Destination.SETTINGS.route) {
                SettingsScreen(onCityClick = { navController.navigate("city_picker") })
            }
            composable("city_picker") {
                CityPickerScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
