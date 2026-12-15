package ir.timeir

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.PersianDigits
import ir.timeir.ui.calendar.TODAY_CELL_TEST_TAG
import ir.timeir.ui.navigation.CALENDAR_MENU_ITEM_TEST_TAG
import ir.timeir.ui.navigation.CALENDAR_NAV_TEST_TAG
import ir.timeir.ui.navigation.PRAYER_MENU_ITEM_TEST_TAG
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

    private val app: TimeIrApp get() = ApplicationProvider.getApplicationContext()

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
            container.refreshDerivedState()
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithText("تقویم").fetchSemanticsNodes().isNotEmpty()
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
    }

    @Test
    fun tapping_today_opens_the_day_board_with_work_personal_tasks_journal_and_events() {
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()

        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("کارهای کاری").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر روز").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("کارهای کاری").onFirst().assertIsDisplayed()

        // Scroll the board to the sections below the fold.
        val board = rule.onAllNodes(hasScrollAction()).onFirst()
        board.performScrollToNode(hasText("کارهای شخصی"))
        rule.onAllNodesWithText("کارهای شخصی").onFirst().assertIsDisplayed()
        board.performScrollToNode(hasText("دفتر خاطرات"))
        rule.onAllNodesWithText("دفتر خاطرات").onFirst().assertIsDisplayed()
        board.performScrollToNode(hasText("سالگردها"))
        rule.onAllNodesWithText("سالگردها").onFirst().assertIsDisplayed()
        board.performScrollToNode(hasText("مناسبت‌های تقویم"))
        rule.onAllNodesWithText("مناسبت‌های تقویم").onFirst().assertIsDisplayed()
    }

    @Test
    fun a_task_can_be_added_from_the_day_board_and_appears_on_it() {
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("افزودن کار").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("افزودن کار").onFirst().performClick()

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("کار جدید").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("خرید نان تازه")
        rule.onAllNodesWithText("ذخیره").onFirst().performClick()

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
        rule.onAllNodesWithText("هنوز کار کاری ثبت نکردی").onFirst().assertIsDisplayed()

        rule.onAllNodesWithText("دفتر خاطرات").onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("هنوز صفحه‌ای نداری").onFirst().assertIsDisplayed()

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
        rule.onAllNodesWithText("اعلان‌ها").onFirst().assertIsDisplayed()

        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("نسخه", substring = true))
        rule.onAllNodesWithText("نسخه", substring = true).onFirst().assertIsDisplayed()
        rule.onAllNodesWithText(BuildConfig.VERSION_NAME, substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun calendar_tab_opens_the_upward_menu_with_prayer_times_and_calendar() {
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

        // The same menu leads back to the calendar.
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(CALENDAR_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(CALENDAR_MENU_ITEM_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).assertIsDisplayed()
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
            rule.onAllNodesWithText("کارهای کاری").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("کارهای کاری").onFirst().assertIsDisplayed()
    }
}
