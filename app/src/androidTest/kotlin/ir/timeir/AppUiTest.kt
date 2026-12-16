package ir.timeir

import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.health.Mood
import ir.timeir.domain.health.Symptom
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalBlockStyle
import ir.timeir.domain.planner.JournalInkStroke
import ir.timeir.domain.planner.JournalInkTool
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import ir.timeir.ui.calendar.CALENDAR_DAY_CARD_TEST_TAG
import ir.timeir.ui.calendar.GO_TO_DATE_TEST_TAG
import ir.timeir.ui.calendar.TODAY_CELL_TEST_TAG
import ir.timeir.ui.calendar.calendarDayTestTag
import ir.timeir.ui.components.pickerDayTestTag
import ir.timeir.ui.health.HEALTH_SCREEN_TEST_TAG
import ir.timeir.ui.health.healthDayTestTag
import ir.timeir.ui.journal.JOURNAL_ADD_ITEM_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_DRAW_FAB_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_DRAW_TOOLBAR_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_INSERT_SHEET_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_INK_OVERLAY_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_LIBRARY_FAB_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_LIBRARY_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_SCREEN_TEST_TAG
import ir.timeir.ui.journal.JournalExportFormat
import ir.timeir.ui.journal.exportJournalNote
import ir.timeir.ui.journal.journalInsertOptionTestTag
import ir.timeir.ui.navigation.CALENDAR_MENU_ITEM_TEST_TAG
import ir.timeir.ui.navigation.CALENDAR_NAV_TEST_TAG
import ir.timeir.ui.navigation.HEALTH_MENU_ITEM_TEST_TAG
import ir.timeir.ui.navigation.PRAYER_MENU_ITEM_TEST_TAG
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Drives the real Compose UI on the device: the calendar month, the day board,
 * the planner tabs, the converter and settings. This replaces manual tapping
 * when adb input injection is unavailable (MIUI blocks it unless "USB debugging
 * (Security settings)" is enabled).
 */
@RunWith(AndroidJUnit4::class)
class AppUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val app: AzarApp get() = ApplicationProvider.getApplicationContext()

    private val today: JalaliDate get() = JalaliDate.fromGregorian(LocalDate.now())

    @Before
    fun resetStateAndWaitForTheCalendar() {
        runBlocking {
            val container = app.container
            container.settingsRepository.setOnboardingCompleted()
            val data = container.plannerRepository.snapshot()
            data.tasks.forEach { container.plannerRepository.deleteTask(it.id) }
            data.journal.forEach { container.plannerRepository.deleteJournalPage(it.id) }
            data.anniversaries.forEach { container.plannerRepository.deleteAnniversary(it.id) }
            container.settingsRepository.setPrayerTimesEnabled(true)
            container.settingsRepository.setPrayerCityId("tehran")
            // Reset the women's health tracker to defaults for every test.
            container.healthRepository.snapshot().logs.forEach { container.healthRepository.deleteLog(it.date) }
            container.healthRepository.setProfile(28, 5)
            container.settingsRepository.setWomenHealthEnabled(false)
            container.settingsRepository.setPeriodReminderEnabled(true)
            container.settingsRepository.setPmsReminderEnabled(true)
            container.settingsRepository.setFertilityReminderEnabled(true)
            container.settingsRepository.setFontScale(1f)
            container.settingsRepository.setHighContrast(false)
            container.settingsRepository.setCalendarWidgetAlpha(0.82f)
            container.refreshDerivedState()
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            // The first poll can run before the Compose root is attached; treat
            // "no compose hierarchies yet" as "not ready" instead of failing.
            runCatching { rule.onAllNodesWithText("تقویم").fetchSemanticsNodes().isNotEmpty() }
                .getOrDefault(false)
        }
    }

    private fun openTab(label: String) {
        rule.onAllNodesWithText(label).onFirst().performClick()
        rule.waitForIdle()
    }

    @Test
    fun calendar_shows_the_current_jalali_month_and_today_is_highlighted() {
        val header = "${CalendarNames.jalaliMonths[today.month - 1]} ${PersianDigits.toPersian(today.year)}"
        rule.onAllNodesWithText(header, substring = true).onFirst().assertIsDisplayed()
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).assertIsDisplayed()
        // The header's second and third lines describe the active date, not the month range.
        val todayDate = today.toGregorian()
        rule.onAllNodesWithText("میلادی: " + DateFormatters.gregorian(todayDate)).onFirst().assertIsDisplayed()
        val hijri = HijriCalendar.fromGregorian(todayDate)
        rule.onAllNodesWithText("قمری: " + DateFormatters.hijri(hijri)).onFirst().assertIsDisplayed()
    }

    @Test
    fun tapping_today_opens_the_day_board_with_events_anniversaries_tasks_journal_and_events() {
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()

        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر روز").onFirst().assertIsDisplayed()
        // New order: events come first, then anniversaries (سالگردها و ماهگردها),
        // and only after them the tasks, journal and work sections.
        rule.onAllNodesWithText("مناسبت‌های تقویم").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("سالگردها و ماهگردها").onFirst().assertIsDisplayed()

        // Scroll the board to the sections below the fold.
        val board = rule.onAllNodes(hasScrollAction()).onFirst()
        board.performScrollToNode(hasText("برنامه‌های کاری و درسی"))
        rule.onAllNodesWithText("برنامه‌های کاری و درسی").onFirst().assertIsDisplayed()
        board.performScrollToNode(hasText("کارهای شخصی"))
        rule.onAllNodesWithText("کارهای شخصی").onFirst().assertIsDisplayed()
        board.performScrollToNode(hasText("دفتر خاطرات"))
        rule.onAllNodesWithText("دفتر خاطرات").onFirst().assertIsDisplayed()
    }

    @Test
    fun a_task_can_be_added_from_the_day_board_and_appears_on_it() {
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }
        // Events and anniversaries come first now, so scroll to the personal tasks section.
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("کارهای شخصی"))
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("افزودن کار").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("افزودن کار").onFirst().performClick()

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("کار جدید").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("خرید نان تازه")
        rule.onAllNodesWithText("ذخیره").onFirst().performScrollTo().performClick()

        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("خرید نان تازه").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("خرید نان تازه").onFirst().assertIsDisplayed()
        // The task was really persisted.
        val stored = runBlocking { app.container.plannerRepository.snapshot().tasks }
        org.junit.Assert.assertTrue(stored.any { it.title == "خرید نان تازه" && it.date == today.toGregorian() })
    }

    @Test
    fun planner_tab_shows_work_journal_and_anniversaries_with_their_empty_states() {
        openTab("برنامه")

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("برنامه‌ریز من").onFirst().assertIsDisplayed()
        // The work tab is the default one.
        rule.onAllNodesWithText("هنوز برنامهٔ کاری یا درسی ثبت نکردی").onFirst().assertIsDisplayed()

        rule.onAllNodesWithText("دفتر خاطرات").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_LIBRARY_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر خاطراتت هنوز یادداشتی ندارد").onFirst().assertIsDisplayed()

        rule.onAllNodesWithText("سالگردها").onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("هنوز سالگردی ثبت نکردی").onFirst().assertIsDisplayed()
    }

    @Test
    fun converter_tab_shows_year_month_day_and_the_result() {
        openTab("تبدیل تاریخ")

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("نتیجه").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("سال").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("ماه").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("روز").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText(PersianDigits.toPersian(today.year), substring = true)
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun settings_tab_shows_appearance_reminders_and_the_version() {
        openTab("تنظیمات")

        rule.onAllNodesWithText("ظاهر").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("دسترسی‌پذیری و راحتی").onFirst().assertIsDisplayed()

        val list = rule.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("اعلان‌ها"))
        rule.onAllNodesWithText("اعلان‌ها").onFirst().assertIsDisplayed()
        list.performScrollToNode(hasText("نسخه", substring = true))
        rule.onAllNodesWithText("نسخه", substring = true).onFirst().assertIsDisplayed()
        rule.onAllNodesWithText(BuildConfig.VERSION_NAME, substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun settings_has_accessibility_widget_and_backup_controls_and_changes_font_scale() {
        openTab("تنظیمات")
        val list = rule.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("دسترسی‌پذیری و راحتی"))
        rule.onAllNodesWithText("اندازهٔ متن برنامه").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("بزرگ").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            runBlocking { app.container.settingsRepository.settings.first().fontScale == 1.18f }
        }
        rule.waitForIdle()
        list.performScrollToNode(hasText("شفافیت ویجت تقویم"))
        rule.onAllNodesWithText("شفافیت ویجت تقویم").onFirst().assertIsDisplayed()
        list.performScrollToNode(hasText("گرفتن فایل پشتیبان"))
        rule.onAllNodesWithText("گرفتن فایل پشتیبان").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("بازیابی از فایل پشتیبان").onFirst().assertIsDisplayed()
    }

    @Test
    fun cute_calendar_widget_is_registered_with_the_system() {
        val providers = AppWidgetManager.getInstance(app).installedProviders
        assertTrue(
            "TransparentCalendarWidgetReceiver must be registered",
            providers.any { it.provider.className == "ir.timeir.widget.TransparentCalendarWidgetReceiver" },
        )
    }

    @Test
    fun calendar_tab_navigates_from_other_destinations_and_opens_the_menu_only_when_already_on_calendar() {
        // Already on the calendar: tapping opens the upward menu.
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("اوقات شرعی").onFirst().assertIsDisplayed()
        rule.onAllNodes(hasTestTag(CALENDAR_MENU_ITEM_TEST_TAG)).onFirst().assertIsDisplayed()

        // Choosing «اوقات شرعی» opens the prayer screen of the configured city.
        rule.onNodeWithTag(PRAYER_MENU_ITEM_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("اوقات امروز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("تهران").onFirst().assertIsDisplayed()

        // From prayer times, tapping the calendar tab goes straight to the calendar
        // without opening the menu.
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "tapping the calendar tab outside the calendar must not open the menu",
            rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isEmpty(),
        )

        // Now on the calendar: a second tap opens the menu and its «تقویم» item returns.
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(CALENDAR_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(CALENDAR_MENU_ITEM_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).assertIsDisplayed()

        // From another bottom tab the calendar tab navigates directly, no menu.
        openTab("برنامه")
        rule.waitForIdle()
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        assertTrue(
            "navigating from another tab must go straight to the calendar",
            rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun turning_prayer_times_off_hides_the_menu_entry() {
        runBlocking { app.container.settingsRepository.setPrayerTimesEnabled(false) }
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 5_000) {
            val settings = runBlocking { app.container.settingsRepository.settings.first() }
            !settings.prayerTimesEnabled
        }

        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).assertIsDisplayed()
        org.junit.Assert.assertTrue(
            "no menu may open when prayer times are disabled",
            rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isEmpty(),
        )
        // Leave the default for the other tests.
        runBlocking { app.container.settingsRepository.setPrayerTimesEnabled(true) }
        rule.waitForIdle()
    }

    @Test
    fun the_date_notification_tap_opens_the_summary_and_the_summary_opens_the_day_board() {
        val today = LocalDate.now().toString()
        // MainActivity is singleTask, so tapping the notification delivers its
        // extras to the existing instance through onNewIntent; feed the same
        // extras in directly to exercise that handler. The intent keeps the
        // launcher action/category/component of the original launch intent so
        // ActivityScenario still recognises the activity afterwards.
        rule.activityRule.scenario.onActivity { activity ->
            activity.onNewIntent(
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = android.content.ComponentName(activity, MainActivity::class.java)
                    putExtra(MainActivity.EXTRA_OPEN_DATE, today)
                    putExtra(MainActivity.EXTRA_OPEN_SUMMARY, true)
                },
            )
        }
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("خلاصهٔ روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("خلاصهٔ روز").onFirst().assertIsDisplayed()
        // Counts of the day and the official events at the bottom.
        rule.onAllNodesWithText("کارها").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("صفحه‌های دفتر").onFirst().assertIsDisplayed()
        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("مناسبت‌های روز"))
        rule.onAllNodesWithText("مناسبت‌های روز").onFirst().assertIsDisplayed()

        // The summary links on to the full day board.
        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("مشاهدهٔ برنامهٔ کامل روز"))
        rule.onAllNodesWithText("مشاهدهٔ برنامهٔ کامل روز").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("برنامه‌های کاری و درسی").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("برنامه‌های کاری و درسی").onFirst().assertIsDisplayed()
    }

    @Test
    fun calendar_menu_opens_the_womens_health_screen_and_a_day_can_be_logged() {
        val gregorianToday = LocalDate.now()
        runBlocking {
            val health = app.container.healthRepository
            // Two periods 28 days apart: the previous one (-38..-34) and the
            // latest one started 10 days ago (-10..-7). Today is therefore day
            // 11 of the cycle and inside the fertile window (ovulation is in 4 days).
            for (offset in listOf(38L, 37L, 36L, 35L, 34L)) {
                health.saveLog(HealthLog(date = gregorianToday.minusDays(offset), flow = FlowLevel.MEDIUM))
            }
            for (offset in listOf(10L, 9L, 8L, 7L)) {
                health.saveLog(HealthLog(date = gregorianToday.minusDays(offset), flow = FlowLevel.LIGHT))
            }
            health.saveLog(
                HealthLog(
                    date = gregorianToday.minusDays(9),
                    flow = FlowLevel.MEDIUM,
                    symptoms = listOf(Symptom.CRAMPS),
                    mood = Mood.SENSITIVE,
                    note = "کمی خسته",
                ),
            )
            app.container.settingsRepository.setWomenHealthEnabled(true)
            app.container.refreshDerivedState()
        }
        rule.waitUntil(timeoutMillis = 5_000) {
            runBlocking { app.container.settingsRepository.settings.first().womenHealthEnabled }
        }
        rule.waitForIdle()

        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(HEALTH_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("سلامت بانوان").onFirst().assertIsDisplayed()
        rule.onNodeWithTag(HEALTH_MENU_ITEM_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodes(hasTestTag(HEALTH_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("پایش سلامت بانوان").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("روز ۱۱ از چرخه").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("پریود بعدی").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("روزهای باروری", substring = true).onFirst().assertIsDisplayed()

        // Open today's cell in the health calendar and log a heavy flow day.
        val scroll = rule.onAllNodes(hasScrollAction()).onFirst()
        val todayTag = healthDayTestTag(gregorianToday)
        scroll.performScrollToNode(hasTestTag(todayTag))
        rule.onNodeWithTag(todayTag).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ثبت روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("شدید").onFirst().performClick()
        rule.onAllNodesWithText("ذخیره").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            runBlocking {
                app.container.healthRepository.snapshot().logOn(gregorianToday)?.flow == FlowLevel.HEAVY
            }
        }
        assertEquals(
            FlowLevel.HEAVY,
            runBlocking { app.container.healthRepository.snapshot().logOn(gregorianToday)?.flow },
        )
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ثبت روز").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun opening_womens_health_from_settings_does_not_trap_the_settings_tab() {
        runBlocking {
            app.container.settingsRepository.setWomenHealthEnabled(true)
            app.container.refreshDerivedState()
        }
        rule.waitUntil(timeoutMillis = 5_000) {
            runBlocking { app.container.settingsRepository.settings.first().womenHealthEnabled }
        }
        rule.waitForIdle()

        openTab("تنظیمات")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ظاهر").fetchSemanticsNodes().isNotEmpty()
        }
        // Scroll the settings list down to the women's health section and open it.
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("باز کردن"))
        rule.onAllNodesWithText("باز کردن").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodes(hasTestTag(HEALTH_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }

        // Tapping the Settings tab must show Settings again instead of restoring
        // the health screen from the settings tab's saved stack.
        rule.onAllNodesWithText("تنظیمات").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(HEALTH_SCREEN_TEST_TAG)).fetchSemanticsNodes().isEmpty()
        }
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("باز کردن پایش سلامت بانوان").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("باز کردن پایش سلامت بانوان").onFirst().assertIsDisplayed()
        assertTrue(
            "health screen must not be shown after tapping the Settings tab",
            rule.onAllNodes(hasTestTag(HEALTH_SCREEN_TEST_TAG)).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun tapping_a_day_selects_it_with_counts_and_events_and_the_active_day_again_opens_details() {
        val todayJ = today
        val monthLength = JalaliDate(todayJ.year, todayJ.month, 1).monthLength
        val otherDay = if (todayJ.day < monthLength) todayJ.day + 1 else todayJ.day - 1
        val otherJalali = JalaliDate(todayJ.year, todayJ.month, otherDay)
        val otherDate = otherJalali.toGregorian()
        val expectedEvents = app.container.eventsRepository.eventsForDate(otherJalali)

        // First tap: the day becomes active (blue) and stays on the calendar.
        rule.onNodeWithTag(calendarDayTestTag(otherDate)).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).assertIsDisplayed()
        rule.onAllNodesWithText(DateFormatters.jalaliWithWeekday(otherJalali)).onFirst().assertIsDisplayed()
        // The header follows the active date.
        rule.onAllNodesWithText("میلادی: " + DateFormatters.gregorian(otherDate)).onFirst().assertIsDisplayed()
        rule.onAllNodesWithText(
            "قمری: " + DateFormatters.hijri(HijriCalendar.fromGregorian(otherDate)),
        ).onFirst().assertIsDisplayed()
        // Only counts are shown for tasks / journal pages / anniversaries.
        rule.onAllNodesWithText("۰ کار", substring = true).onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("۰ صفحهٔ دفتر", substring = true).onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("۰ سالگرد", substring = true).onFirst().assertIsDisplayed()
        // Events of the day are shown at the bottom of the card.
        rule.onAllNodesWithText("مناسبت‌های روز").onFirst().assertIsDisplayed()
        rule.waitUntil(timeoutMillis = 5_000) {
            if (expectedEvents.isNotEmpty()) {
                rule.onAllNodesWithText(expectedEvents.first().rule.title).fetchSemanticsNodes().isNotEmpty()
            } else {
                rule.onAllNodesWithText("مناسبتی برای این روز ثبت نشده").fetchSemanticsNodes().isNotEmpty()
            }
        }
        if (expectedEvents.isNotEmpty()) {
            rule.onAllNodesWithText(expectedEvents.first().rule.title).onFirst().assertIsDisplayed()
        } else {
            rule.onAllNodesWithText("مناسبتی برای این روز ثبت نشده").onFirst().assertIsDisplayed()
        }
        // With no anniversaries/monthly anniversaries on the day, that section is hidden.
        rule.waitForIdle()
        assertTrue(
            "anniversaries section must be hidden when the day has none",
            rule.onAllNodesWithText("سالگردها و ماهگردها").fetchSemanticsNodes().isEmpty(),
        )

        // Second tap on the active day opens the details board.
        rule.onNodeWithTag(calendarDayTestTag(otherDate)).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر روز").onFirst().assertIsDisplayed()
    }

    @Test
    fun monthly_anniversary_is_listed_in_the_calendar_card_and_day_board() {
        val todayJ = today
        val monthLength = JalaliDate(todayJ.year, todayJ.month, 1).monthLength
        val otherDay = if (todayJ.day < monthLength) todayJ.day + 1 else todayJ.day - 1
        val otherJalali = JalaliDate(todayJ.year, todayJ.month, otherDay)
        val otherDate = otherJalali.toGregorian()
        runBlocking {
            app.container.plannerRepository.saveAnniversary(
                Anniversary(
                    title = "ماهگرد تست",
                    month = 1,
                    day = otherJalali.day,
                    startYear = todayJ.year - 1,
                    reminder = false,
                    recurrence = AnniversaryRecurrence.MONTHLY,
                ),
            )
        }

        // First tap selects the day; the bottom card lists the monthly anniversary.
        rule.onNodeWithTag(calendarDayTestTag(otherDate)).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ماهگرد تست").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("ماهگرد تست").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("ماهگرد · ", substring = true).onFirst().assertIsDisplayed()

        // Second tap opens the day board where the same monthly anniversary is in
        // the anniversaries section.
        rule.onNodeWithTag(calendarDayTestTag(otherDate)).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("سالگردها و ماهگردها"))
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ماهگرد تست").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("ماهگرد تست").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("ماهگرد · ", substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun journal_is_a_free_document_that_adds_items_and_auto_saves_them() {
        // Open today's day board and its journal section.
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("دفتر خاطرات"))
        rule.onAllNodesWithText("نوشتن صفحه").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }

        // Add a checklist item from the insert sheet; the app lays it out automatically.
        rule.onNodeWithTag(JOURNAL_ADD_ITEM_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_INSERT_SHEET_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(journalInsertOptionTestTag(JournalBlockStyle.CHECKLIST)).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasText("مورد چک‌لیست…")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("خرید نان")

        // The document auto-saves shortly after typing.
        rule.waitUntil(timeoutMillis = 8_000) {
            runBlocking {
                app.container.plannerRepository.snapshot().journal.any { page ->
                    page.blocks.any { it.text == "خرید نان" && it.style == JournalBlockStyle.CHECKLIST }
                }
            }
        }
    }

    @Test
    fun journal_library_creates_a_new_note_from_the_fab_and_autosaves_it() {
        openTab("برنامه")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر خاطرات").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_LIBRARY_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }

        // The library's new-note FAB opens a fresh note editor.
        rule.onNodeWithTag(JOURNAL_LIBRARY_FAB_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("یادداشت آزمایشی")
        rule.waitUntil(timeoutMillis = 8_000) {
            runBlocking {
                app.container.plannerRepository.snapshot().journal.any { it.title == "یادداشت آزمایشی" }
            }
        }

        // Back to the library: the new note is listed as a card.
        rule.onNodeWithContentDescription("بازگشت").performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_LIBRARY_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("یادداشت آزمایشی").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("یادداشت آزمایشی").onFirst().assertIsDisplayed()
    }

    @Test
    fun calendar_keeps_its_size_when_the_selected_day_has_many_anniversaries() {
        val before = rule.onNodeWithTag(TODAY_CELL_TEST_TAG).fetchSemanticsNode().boundsInRoot
        val todayJ = today
        runBlocking {
            val repo = app.container.plannerRepository
            repeat(10) { index ->
                repo.saveAnniversary(
                    Anniversary(
                        title = "سالگرد آزمایشی ${PersianDigits.toPersian(index + 1)}",
                        month = todayJ.month,
                        day = todayJ.day,
                        startYear = todayJ.year - (index + 1),
                        reminder = false,
                    ),
                )
            }
        }
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("سالگرد آزمایشی ۱۰").fetchSemanticsNodes().isNotEmpty()
        }
        val after = rule.onNodeWithTag(TODAY_CELL_TEST_TAG).fetchSemanticsNode().boundsInRoot
        assertEquals("the month grid height must stay fixed", before.height, after.height, 1.5f)
        assertEquals("the month grid top must stay fixed", before.top, after.top, 1.5f)
        rule.onNodeWithTag(CALENDAR_DAY_CARD_TEST_TAG, useUnmergedTree = true).assert(hasScrollAction())
    }

    @Test
    fun journal_page_draws_and_erases_directly_on_the_note() {
        openTab("برنامه")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر خاطرات").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_LIBRARY_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(JOURNAL_LIBRARY_FAB_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }

        // The pen button turns the note page itself into a canvas.
        rule.onNodeWithTag(JOURNAL_DRAW_FAB_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_DRAW_TOOLBAR_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(JOURNAL_INK_OVERLAY_TEST_TAG).performTouchInput {
            swipe(start = Offset(120f, 180f), end = Offset(420f, 300f), durationMillis = 300)
        }
        rule.waitUntil(timeoutMillis = 8_000) {
            runBlocking {
                app.container.plannerRepository.snapshot().journal.any { it.ink.isNotEmpty() }
            }
        }
        rule.waitForIdle()
        Thread.sleep(600)

        // Switch to the eraser and touch the stroke: the page ink layer clears.
        rule.onAllNodesWithText("پاک‌کن").onFirst().performScrollTo().performClick()
        rule.onNodeWithTag(JOURNAL_INK_OVERLAY_TEST_TAG).performTouchInput {
            swipe(start = Offset(120f, 180f), end = Offset(150f, 200f), durationMillis = 200)
        }
        rule.waitUntil(timeoutMillis = 8_000) {
            runBlocking {
                app.container.plannerRepository.snapshot().journal.none { it.ink.isNotEmpty() }
            }
        }
        rule.onAllNodesWithText("تمام").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_DRAW_TOOLBAR_TEST_TAG)).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun journal_library_export_writes_real_png_and_pdf_files() {
        val page = JournalPage(
            date = today.toGregorian(),
            title = "خروجی آزمایشی",
            paper = JournalPaper.GRID,
            folder = "آزمایش",
            tags = listOf("خروجی"),
            blocks = listOf(
                JournalBlock(kind = JournalBlockKind.TEXT, text = "یک یادداشت برای آزمایش خروجی تصویر و پی‌دی‌اف."),
                JournalBlock(
                    kind = JournalBlockKind.INK,
                    ink = listOf(
                        JournalInkStroke(
                            points = listOf(0.1f, 0.2f, 0.5f, 0.7f, 0.9f, 0.3f),
                            color = 0xFF6D5DF6,
                            width = 0.02f,
                            opacity = 0.9f,
                            tool = JournalInkTool.MARKER,
                        ),
                    ),
                ),
            ),
        )
        val photoStore = app.container.photoStore
        val png = runBlocking {
            exportJournalNote(ApplicationProvider.getApplicationContext(), page, photoStore, JournalExportFormat.PNG)
        }
        assertNotNull("PNG export must produce a file", png)
        assertTrue("PNG file must not be empty", png!!.length() > 500L)
        val pngHeader = png.inputStream().use { input -> ByteArray(4).also { input.read(it) } }
        assertEquals(0x89.toByte(), pngHeader[0])
        assertEquals('P'.code.toByte(), pngHeader[1])
        assertEquals('N'.code.toByte(), pngHeader[2])
        assertEquals('G'.code.toByte(), pngHeader[3])

        val pdf = runBlocking {
            exportJournalNote(ApplicationProvider.getApplicationContext(), page, photoStore, JournalExportFormat.PDF)
        }
        assertNotNull("PDF export must produce a file", pdf)
        assertTrue("PDF file must not be empty", pdf!!.length() > 500L)
        val pdfHeader = pdf.inputStream().use { input -> ByteArray(4).also { input.read(it) } }
        assertEquals("%PDF", String(pdfHeader))
    }

    @Test
    fun go_to_date_jumps_to_the_chosen_month_and_day_and_today_button_still_works() {
        val todayJ = today
        val targetJalali = if (todayJ.month == 12) {
            JalaliDate(todayJ.year + 1, 1, 1)
        } else {
            JalaliDate(todayJ.year, todayJ.month + 1, 1)
        }
        val targetDate = targetJalali.toGregorian()
        val currentMonthLabel =
            "${CalendarNames.jalaliMonths[todayJ.month - 1]} ${PersianDigits.toPersian(todayJ.year)}"
        val targetMonthLabel =
            "${CalendarNames.jalaliMonths[targetJalali.month - 1]} ${PersianDigits.toPersian(targetJalali.year)}"

        rule.onNodeWithTag(GO_TO_DATE_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب روز").fetchSemanticsNodes().isNotEmpty()
        }
        // Move the picker to the next month and pick its first day.
        rule.onNodeWithContentDescription("ماه بعد").performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(pickerDayTestTag(targetDate))).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(pickerDayTestTag(targetDate)).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(pickerDayTestTag(targetDate))).fetchSemanticsNodes().isEmpty()
        }

        // The calendar goes to the chosen month and the chosen day is active.
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText(targetMonthLabel).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText(DateFormatters.jalaliWithWeekday(targetJalali)).onFirst().assertIsDisplayed()

        // "امروز" appears while browsing another month; tapping it returns to
        // today's month and selects today again.
        rule.onAllNodesWithText("امروز").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("امروز").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText("امروز · " + DateFormatters.jalaliWithWeekday(todayJ))
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText(currentMonthLabel).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).assertIsDisplayed()
        rule.waitForIdle()
        assertTrue(
            "the امروز button should hide again on the current month",
            rule.onAllNodesWithText("امروز").fetchSemanticsNodes().isEmpty(),
        )
    }
}
