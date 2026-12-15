package ir.timeir

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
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
            data.memories.forEach { container.plannerRepository.deleteMemory(it.id) }
            data.anniversaries.forEach { container.plannerRepository.deleteAnniversary(it.id) }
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
    fun tapping_today_opens_the_day_board_with_tasks_memories_anniversaries_and_events() {
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()

        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("کارهای روز").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("دفتر روز").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("کارهای روز").onFirst().assertIsDisplayed()

        // Scroll the board to the sections below the fold.
        val board = rule.onAllNodes(hasScrollAction()).onFirst()
        board.performScrollToNode(hasText("خاطره‌ها"))
        rule.onAllNodesWithText("خاطره‌ها").onFirst().assertIsDisplayed()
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
    fun planner_tab_shows_tasks_memories_and_anniversaries_with_their_empty_states() {
        openTab("برنامه")

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("برنامه‌ریز من").onFirst().assertIsDisplayed()
        rule.onAllNodesWithText("هنوز کاری ثبت نکردی").onFirst().assertIsDisplayed()

        rule.onAllNodesWithText("خاطرات").onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("هنوز خاطره‌ای نداری").onFirst().assertIsDisplayed()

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
}
