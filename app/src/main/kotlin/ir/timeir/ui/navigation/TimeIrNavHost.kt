package ir.timeir.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.timeir.R
import ir.timeir.ui.calendar.CalendarScreen
import ir.timeir.ui.converter.ConverterScreen
import ir.timeir.ui.planner.DayBoardScreen
import ir.timeir.ui.planner.PlannerScreen
import ir.timeir.ui.settings.SettingsScreen
import java.time.LocalDate

private enum class Destination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    CALENDAR("calendar", R.string.nav_calendar, Icons.Filled.CalendarMonth),
    PLANNER("planner", R.string.nav_planner, Icons.Filled.Checklist),
    CONVERTER("converter", R.string.nav_converter, Icons.Filled.SwapHoriz),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings),
}

private const val DAY_ROUTE = "day/{date}"

/** Route of a planner day board; [date] is an ISO local date (yyyy-MM-dd). */
fun dayRoute(date: LocalDate): String = "day/$date"

/**
 * App navigation: four bottom-bar tabs plus the full-screen day board.
 *
 * [openDate] is set when a notification is tapped; it opens that day's board
 * and is then consumed via [onOpenDateConsumed].
 */
@Composable
fun TimeIrNavHost(
    openDate: LocalDate? = null,
    onOpenDateConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isMainRoute = Destination.entries.any { it.route == currentRoute }

    LaunchedEffect(openDate) {
        if (openDate != null) {
            navController.navigate(dayRoute(openDate)) { launchSingleTop = true }
            onOpenDateConsumed()
        }
    }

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
            composable(Destination.CALENDAR.route) {
                CalendarScreen(onOpenDay = { date -> navController.navigate(dayRoute(date)) })
            }
            composable(Destination.PLANNER.route) {
                PlannerScreen(onOpenDay = { date -> navController.navigate(dayRoute(date)) })
            }
            composable(Destination.CONVERTER.route) { ConverterScreen() }
            composable(Destination.SETTINGS.route) { SettingsScreen() }
            composable(
                route = DAY_ROUTE,
                arguments = listOf(navArgument("date") { type = NavType.StringType }),
            ) { entry ->
                val date = entry.arguments?.getString("date")
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (date != null) {
                    DayBoardScreen(date = date, onBack = { navController.popBackStack() })
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
        }
    }
}
