package ir.timeir.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Female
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
import ir.timeir.ui.health.HealthScreen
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
private const val NEW_JOURNAL_ROUTE = "journalNew/{date}"
private const val NOTE_ROUTE = "note/{date}/{pageId}"
private const val PRAYER_ROUTE = "prayer"
private const val HEALTH_ROUTE = "health"

/** Route of a planner day board; [date] is an ISO local date (yyyy-MM-dd). */
fun dayRoute(date: LocalDate): String = "day/$date"

/** Route of the compact day summary opened from the date notification. */
fun summaryRoute(date: LocalDate): String = "summary/$date"

/** Route of a day's journal editor. */
fun journalRoute(date: LocalDate): String = "journal/$date"

/** Route of a brand-new journal entry for [date] (from the library FAB). */
fun newJournalRoute(date: LocalDate): String = "journalNew/$date"

/** Route of an existing journal entry (note) from the library. */
fun noteRoute(date: LocalDate, pageId: String): String = "note/$date/$pageId"

/** Test tags for the calendar tab and its upward menu (used by UI tests). */
const val CALENDAR_NAV_TEST_TAG = "calendar-nav"
const val CALENDAR_MENU_TEST_TAG = "calendar-menu"
const val PRAYER_MENU_ITEM_TEST_TAG = "prayer-menu-item"
const val HEALTH_MENU_ITEM_TEST_TAG = "health-menu-item"
const val CALENDAR_MENU_ITEM_TEST_TAG = "calendar-menu-item"

/**
 * App navigation: four bottom-bar tabs plus full-screen day board, day summary,
 * journal book, prayer times and the women's health screen.
 *
 * The bottom-right "تقویم" tab opens an upward menu with «اوقات شرعی»,
 * «سلامت بانوان» and «تقویم»; a feature's entry disappears when it is turned
 * off in Settings, and when both are off the tap goes straight to the calendar.
 *
 * [openDate] is set when a notification is tapped. Notifications open the day
 * summary ([openSummary] = true) so the user sees the day at a glance; task
 * reminders open the board directly. [openHealth] opens the health screen from
 * a cycle reminder notification.
 */
@Composable
fun AzarNavHost(
    openDate: LocalDate? = null,
    openSummary: Boolean = false,
    openHealth: Boolean = false,
    onOpenDateConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isMainRoute = Destination.entries.any { it.route == currentRoute } ||
        currentRoute == PRAYER_ROUTE || currentRoute == HEALTH_ROUTE
    val settings by appContainer().settingsRepository.settings
        .collectAsState(initial = AppSettings())

    LaunchedEffect(openDate, openSummary, openHealth) {
        when {
            openDate != null -> {
                navController.navigate(
                    if (openSummary) summaryRoute(openDate) else dayRoute(openDate),
                ) { launchSingleTop = true }
                onOpenDateConsumed()
            }

            openHealth -> {
                navController.navigate(HEALTH_ROUTE) { launchSingleTop = true }
                onOpenDateConsumed()
            }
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
                                    currentRoute == PRAYER_ROUTE || currentRoute == HEALTH_ROUTE,
                                onCalendar = currentRoute == Destination.CALENDAR.route,
                                prayerEnabled = settings.prayerTimesEnabled,
                                healthEnabled = settings.womenHealthEnabled,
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
            composable(HEALTH_ROUTE) { HealthScreen() }
            composable(Destination.PLANNER.route) {
                PlannerScreen(
                    onOpenDay = { date -> navController.navigate(dayRoute(date)) },
                    onOpenJournal = { date -> navController.navigate(journalRoute(date)) },
                    onNewJournal = { date -> navController.navigate(newJournalRoute(date)) },
                    onOpenJournalEntry = { page -> navController.navigate(noteRoute(page.date, page.id)) },
                )
            }
            composable(Destination.CONVERTER.route) { ConverterScreen() }
            composable(Destination.SETTINGS.route) {
                // Open health as a top-level destination (same navigation as the
                // calendar menu). A plain navigate() would push health onto the
                // settings tab's saved stack, so tapping the Settings tab again
                // would restore health instead of settings.
                SettingsScreen(onOpenHealth = { navController.navigateTab(HEALTH_ROUTE) })
            }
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
            composable(
                route = NEW_JOURNAL_ROUTE,
                arguments = listOf(navArgument("date") { type = NavType.StringType }),
            ) { entry ->
                val date = entry.dateArgumentOrNull()
                if (date != null) {
                    JournalScreen(
                        date = date,
                        startNew = true,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
            composable(
                route = NOTE_ROUTE,
                arguments = listOf(
                    navArgument("date") { type = NavType.StringType },
                    navArgument("pageId") { type = NavType.StringType },
                ),
            ) { entry ->
                val date = entry.dateArgumentOrNull()
                val pageId = entry.arguments?.getString("pageId")
                if (date != null && pageId != null) {
                    JournalScreen(
                        date = date,
                        initialPageId = pageId,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
        }
    }
}

/**
 * The fourth (right-most, in RTL) bottom item.
 *
 * Tapping «تقویم» from any other destination (other tabs, prayer times, health)
 * only navigates to the calendar. Tapping it again **while already on the
 * calendar** opens the upward menu with «اوقات شرعی»، «سلامت بانوان» and
 * «تقویم». Entries of disabled features are hidden; when nothing else is
 * enabled the second tap does nothing so the menu never shows only a single
 * "calendar" option.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.CalendarNavItem(
    navController: NavHostController,
    selected: Boolean,
    onCalendar: Boolean,
    prayerEnabled: Boolean,
    healthEnabled: Boolean,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.nav_calendar)
    val hasMenu = prayerEnabled || healthEnabled

    NavigationBarItem(
        selected = selected,
        modifier = Modifier.testTag(CALENDAR_NAV_TEST_TAG),
        onClick = {
            when {
                onCalendar -> if (hasMenu) menuOpen = true
                else -> navController.navigateTab(Destination.CALENDAR.route)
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
                    if (prayerEnabled) {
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
                    }
                    if (healthEnabled) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.nav_health)) },
                            modifier = Modifier.testTag(HEALTH_MENU_ITEM_TEST_TAG),
                            leadingIcon = {
                                Icon(Icons.Filled.Female, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                navController.navigateTab(HEALTH_ROUTE)
                            },
                        )
                    }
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
