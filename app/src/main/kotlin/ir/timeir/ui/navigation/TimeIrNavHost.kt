package ir.timeir.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.timeir.R
import ir.timeir.data.AppSettings
import ir.timeir.di.appContainer
import ir.timeir.ui.calendar.CalendarScreen
import ir.timeir.ui.converter.ConverterScreen
import ir.timeir.ui.journal.JournalScreen
import ir.timeir.ui.planner.DayBoardScreen
import ir.timeir.ui.planner.PlannerScreen
import ir.timeir.ui.prayer.PrayerScreen
import ir.timeir.ui.settings.SettingsScreen
import ir.timeir.ui.summary.SummaryScreen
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
private const val SUMMARY_ROUTE = "summary/{date}"
private const val JOURNAL_ROUTE = "journal/{date}"
private const val PRAYER_ROUTE = "prayer"

/** Route of a planner day board; [date] is an ISO local date (yyyy-MM-dd). */
fun dayRoute(date: LocalDate): String = "day/$date"

/** Route of the compact day summary opened from the date notification. */
fun summaryRoute(date: LocalDate): String = "summary/$date"

/** Route of a day's journal book. */
fun journalRoute(date: LocalDate): String = "journal/$date"

/** Test tags for the calendar tab and its upward menu (used by UI tests). */
const val CALENDAR_NAV_TEST_TAG = "calendar-nav"
const val CALENDAR_MENU_TEST_TAG = "calendar-menu"
const val PRAYER_MENU_ITEM_TEST_TAG = "prayer-menu-item"
const val CALENDAR_MENU_ITEM_TEST_TAG = "calendar-menu-item"

/**
 * App navigation: four bottom-bar tabs plus full-screen day board, day summary
 * and journal book.
 *
 * The bottom-right "تقویم" tab opens an upward menu with «اوقات شرعی» and
 * «تقویم» (the prayer entry disappears when prayer times are turned off in
 * Settings).
 *
 * [openDate] is set when a notification is tapped. Notifications open the day
 * summary ([openSummary] = true) so the user sees the day at a glance; task
 * reminders open the board directly.
 */
@Composable
fun TimeIrNavHost(
    openDate: LocalDate? = null,
    openSummary: Boolean = false,
    onOpenDateConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isMainRoute = Destination.entries.any { it.route == currentRoute } || currentRoute == PRAYER_ROUTE
    val settings by appContainer().settingsRepository.settings
        .collectAsState(initial = AppSettings())

    LaunchedEffect(openDate, openSummary) {
        if (openDate != null) {
            navController.navigate(
                if (openSummary) summaryRoute(openDate) else dayRoute(openDate),
            ) { launchSingleTop = true }
            onOpenDateConsumed()
        }
    }

    Scaffold(
        bottomBar = {
            if (isMainRoute) {
                NavigationBar {
                    Destination.entries.forEach { dest ->
                        when (dest) {
                            Destination.CALENDAR -> CalendarNavItem(
                                navController = navController,
                                selected = currentRoute == Destination.CALENDAR.route ||
                                    currentRoute == PRAYER_ROUTE,
                                prayerEnabled = settings.prayerTimesEnabled,
                            )

                            else -> {
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navController.navigateTab(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = label) },
                                    label = { Text(label) },
                                )
                            }
                        }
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
            composable(PRAYER_ROUTE) { PrayerScreen() }
            composable(Destination.PLANNER.route) {
                PlannerScreen(
                    onOpenDay = { date -> navController.navigate(dayRoute(date)) },
                    onOpenJournal = { date -> navController.navigate(journalRoute(date)) },
                )
            }
            composable(Destination.CONVERTER.route) { ConverterScreen() }
            composable(Destination.SETTINGS.route) { SettingsScreen() }
            composable(
                route = DAY_ROUTE,
                arguments = listOf(navArgument("date") { type = NavType.StringType }),
            ) { entry ->
                val date = entry.dateArgumentOrNull()
                if (date != null) {
                    DayBoardScreen(
                        date = date,
                        onBack = { navController.popBackStack() },
                        onOpenJournal = { day -> navController.navigate(journalRoute(day)) },
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
            composable(
                route = SUMMARY_ROUTE,
                arguments = listOf(navArgument("date") { type = NavType.StringType }),
            ) { entry ->
                val date = entry.dateArgumentOrNull()
                if (date != null) {
                    SummaryScreen(
                        date = date,
                        onBack = { navController.popBackStack() },
                        onOpenDay = { day -> navController.navigate(dayRoute(day)) },
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
            composable(
                route = JOURNAL_ROUTE,
                arguments = listOf(navArgument("date") { type = NavType.StringType }),
            ) { entry ->
                val date = entry.dateArgumentOrNull()
                if (date != null) {
                    JournalScreen(date = date, onBack = { navController.popBackStack() })
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
        }
    }
}

/**
 * The fourth (right-most, in RTL) bottom item. Tapping it opens an upward menu
 * with «اوقات شرعی» and «تقویم»; when prayer times are disabled the tap goes
 * straight to the calendar, so the menu never shows a dead option.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.CalendarNavItem(
    navController: NavHostController,
    selected: Boolean,
    prayerEnabled: Boolean,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.nav_calendar)

    NavigationBarItem(
        selected = selected,
        modifier = Modifier.testTag(CALENDAR_NAV_TEST_TAG),
        onClick = {
            if (prayerEnabled) {
                menuOpen = true
            } else {
                navController.navigateTab(Destination.CALENDAR.route)
            }
        },
        icon = {
            Box {
                Icon(Destination.CALENDAR.icon, contentDescription = label)
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.testTag(CALENDAR_MENU_TEST_TAG),
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.nav_prayer)) },
                        modifier = Modifier.testTag(PRAYER_MENU_ITEM_TEST_TAG),
                        leadingIcon = {
                            Icon(Icons.Filled.Mosque, contentDescription = null)
                        },
                        onClick = {
                            menuOpen = false
                            navController.navigateTab(PRAYER_ROUTE)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.nav_calendar)) },
                        modifier = Modifier.testTag(CALENDAR_MENU_ITEM_TEST_TAG),
                        leadingIcon = {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                        },
                        onClick = {
                            menuOpen = false
                            navController.navigateTab(Destination.CALENDAR.route)
                        },
                    )
                }
            }
        },
        label = { Text(label) },
    )
}

/** Switches tabs while saving/restoring each tab's state. */
private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Parses the `date` argument of a detail route. */
private fun androidx.navigation.NavBackStackEntry.dateArgumentOrNull(): LocalDate? =
    arguments?.getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
