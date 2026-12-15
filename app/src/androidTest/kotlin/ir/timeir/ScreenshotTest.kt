package ir.timeir

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.MemoryItem
import ir.timeir.domain.planner.TaskColor
import ir.timeir.domain.planner.TaskItem
import ir.timeir.ui.calendar.TODAY_CELL_TEST_TAG
import ir.timeir.ui.planner.TASK_EDITOR_DATE_TAG
import ir.timeir.ui.planner.TASK_EDITOR_TIME_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * Seeds a small demo day, opens each main screen and saves a PNG of it to
 * `Android/data/<package>/files/shots`, which can be pulled with adb to review
 * layout and RTL rendering on the real device.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val app: TimeIrApp get() = context as TimeIrApp
    private val shotsDir: File get() = File(context.getExternalFilesDir(null), "shots").apply { mkdirs() }

    private var stamp = 0L

    @Before
    fun seedDemoData() {
        runBlocking {
            val container = app.container
            container.settingsRepository.setOnboardingCompleted()
            container.settingsRepository.setDateNotificationEnabled(false)
            val repo = container.plannerRepository
            val old = repo.snapshot()
            old.tasks.forEach { repo.deleteTask(it.id) }
            old.memories.forEach { repo.deleteMemory(it.id) }
            old.anniversaries.forEach { repo.deleteAnniversary(it.id) }

            stamp = System.currentTimeMillis()
            val today = LocalDate.now()
            val todayJalali = JalaliDate.fromGregorian(today)

            val giftPhoto = savePhoto("task-gift-$stamp", 0)
            val sunsetA = savePhoto("mem-sunset-a-$stamp", 1)
            val sunsetB = savePhoto("mem-sunset-b-$stamp", 2)
            val cafe = savePhoto("mem-cafe-$stamp", 3)
            val park = savePhoto("mem-park-$stamp", 4)

            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "خرید هدیه تولد",
                    note = "برای سارا، کادوی صورتی با کارت دست‌ساز",
                    time = LocalTime.of(17, 30),
                    reminder = true,
                    color = TaskColor.ROSE,
                    photoIds = listOf(giftPhoto),
                    createdAt = 1,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "تماس با مامان",
                    time = LocalTime.of(20, 0),
                    reminder = true,
                    color = TaskColor.MINT,
                    createdAt = 2,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "پیاده‌روی صبحگاهی",
                    time = LocalTime.of(7, 0),
                    reminder = true,
                    done = true,
                    color = TaskColor.SKY,
                    createdAt = 3,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "خرید نان",
                    note = "از نانوایی سر کوچه",
                    color = TaskColor.PEACH,
                    createdAt = 4,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today.plusDays(1),
                    title = "جلسهٔ ارائه",
                    time = LocalTime.of(10, 0),
                    reminder = true,
                    color = TaskColor.VIOLET,
                    createdAt = 5,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today.minusDays(2),
                    title = "کلاس زبان",
                    time = LocalTime.of(18, 0),
                    reminder = true,
                    color = TaskColor.MINT,
                    done = true,
                    createdAt = 6,
                ),
            )

            repo.saveMemory(
                MemoryItem(
                    date = today,
                    caption = "غروب قشنگ امروز با دوست‌های خوبم",
                    photoIds = listOf(sunsetA, sunsetB),
                    createdAt = 10,
                ),
            )
            repo.saveMemory(
                MemoryItem(
                    date = today,
                    caption = "کافه‌نشینی و خنده‌های امروز",
                    photoIds = listOf(cafe),
                    createdAt = 11,
                ),
            )
            repo.saveMemory(
                MemoryItem(
                    date = today.minusDays(3),
                    caption = "پارک و بستنی",
                    photoIds = listOf(park),
                    createdAt = 12,
                ),
            )

            repo.saveAnniversary(
                Anniversary(
                    title = "تولد مامان",
                    month = todayJalali.month,
                    day = todayJalali.day,
                    startYear = todayJalali.year - 28,
                    reminder = true,
                    createdAt = 20,
                ),
            )
            repo.saveAnniversary(
                Anniversary(
                    title = "سالگرد ازدواج",
                    month = todayJalali.month % 12 + 1,
                    day = 15,
                    startYear = todayJalali.year - 5,
                    reminder = true,
                    createdAt = 21,
                ),
            )
            repo.saveAnniversary(
                Anniversary(
                    title = "تولد بهترین دوست",
                    month = (todayJalali.month + 1) % 12 + 1,
                    day = 3,
                    startYear = todayJalali.year - 24,
                    reminder = true,
                    createdAt = 22,
                ),
            )
            container.refreshDerivedState()
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithText("تقویم").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    private fun photoFile(id: String): File = File(File(context.filesDir, "photos").apply { mkdirs() }, "$id.jpg")

    /** Draws a small pastel "photo" so the screenshots show real decoded images. */
    private fun savePhoto(id: String, variant: Int): String {
        val width = 960
        val height = 680
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palettes = listOf(
            intArrayOf(0xFFFF9DB8.toInt(), 0xFFFFC285.toInt(), 0xFFB9AEFF.toInt()), // gift: rose-peach
            intArrayOf(0xFF7C6BF2.toInt(), 0xFFFF7FA2.toInt(), 0xFFFFC285.toInt()), // sunset
            intArrayOf(0xFF3FA9F5.toInt(), 0xFF8E7CFF.toInt(), 0xFFFF9DB8.toInt()), // dusk
            intArrayOf(0xFF2DBE9A.toInt(), 0xFFB9E86B.toInt(), 0xFFFFC285.toInt()), // cafe
            intArrayOf(0xFF6FE0C2.toInt(), 0xFF8CCBFF.toInt(), 0xFFB9AEFF.toInt()), // park
        )
        val colors = palettes[variant % palettes.size]
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), colors, null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        // Soft light blobs.
        val blob = Paint(Paint.ANTI_ALIAS_FLAG)
        val blobs = listOf(
            Triple(width * 0.28f, height * 0.30f, width * 0.34f),
            Triple(width * 0.74f, height * 0.42f, width * 0.26f),
            Triple(width * 0.55f, height * 0.85f, width * 0.30f),
        )
        blobs.forEachIndexed { index, (cx, cy, r) ->
            val alpha = if (index % 2 == 0) 120 else 90
            blob.shader = RadialGradient(cx, cy, r, intArrayOf(0xFFFFFFFF.toInt() and (alpha shl 24) or 0xFFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, r, blob)
        }
        // A little hill / horizon for the landscape variants.
        if (variant != 0) {
            val hill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x5534196B }
            canvas.drawOval(width * 0.1f, height * 0.68f, width * 0.9f, height * 1.25f, hill)
            val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xBBFFF4C2.toInt() }
            canvas.drawCircle(width * 0.68f, height * 0.34f, width * 0.11f, sun)
        } else {
            val ribbon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x88FFFFFF.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 26f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(width * 0.42f, height * 0.5f, width * 0.42f, height * 0.24f, ribbon)
            canvas.drawLine(width * 0.58f, height * 0.5f, width * 0.58f, height * 0.24f, ribbon)
            canvas.drawCircle(width * 0.5f, height * 0.52f, width * 0.15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() })
        }

        val file = photoFile(id)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        return id
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        Thread.sleep(700)
        // UiAutomation captures the whole display, including dialog windows such
        // as the bottom sheets, which Compose's onRoot() cannot capture.
        val bitmap = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .uiAutomation.takeScreenshot()
        File(shotsDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun openTab(label: String) {
        rule.onAllNodesWithText(label).onFirst().performClick()
        rule.waitForIdle()
        Thread.sleep(300)
    }


    /** The vertical LazyColumn of the day board (not the horizontal memory strip). */
    private fun boardList() = rule.onAllNodes(
        hasScrollAction() and SemanticsMatcher("vertical scroller") { node ->
            node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null
        },
    ).onFirst()
    private fun goBack() {
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        Thread.sleep(300)
    }

    @Test
    fun captureAllScreens() {
        capture("01-calendar")

        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("کارهای روز").fetchSemanticsNodes().isNotEmpty()
        }
        capture("02-day-board-top")

        boardList().performScrollToNode(hasText("سالگردها"))
        capture("03-day-board-bottom")

        boardList().performScrollToNode(hasText("خاطره‌ها"))
        capture("04-day-board-memories")

        goBack()
        // The board is gone once the calendar's today cell is back.
        rule.waitUntil(timeoutMillis = 8_000) {
            runCatching {
                rule.onNodeWithTag(TODAY_CELL_TEST_TAG).fetchSemanticsNode()
            }.isSuccess
        }

        openTab("برنامه")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        capture("05-planner-tasks")

        rule.onAllNodesWithText("خاطرات").onFirst().performClick()
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("خاطرات").fetchSemanticsNodes().isNotEmpty()
        }
        capture("06-planner-memories")

        rule.onAllNodesWithText("سالگردها").onFirst().performClick()
        rule.waitForIdle()
        capture("07-planner-anniversaries")

        openTab("تنظیمات")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ظاهر").fetchSemanticsNodes().isNotEmpty()
        }
        capture("08-settings")

        openTab("تبدیل تاریخ")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("نتیجه").fetchSemanticsNodes().isNotEmpty()
        }
        capture("09-converter")

        // Task editor sheet opened from the planner tab.
        openTab("برنامه")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("کارها").onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("خرید هدیه تولد").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ویرایش کار").fetchSemanticsNodes().isNotEmpty()
        }
        capture("10-task-editor")

        // Jalali date picker opened from the sheet.
        rule.onNodeWithTag(TASK_EDITOR_DATE_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انصراف").fetchSemanticsNodes().isNotEmpty()
        }
        capture("11-date-picker")
        rule.onAllNodesWithText("انصراف").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انصراف").fetchSemanticsNodes().isEmpty()
        }

        // Time picker opened from the sheet.
        rule.onNodeWithTag(TASK_EDITOR_TIME_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب ساعت").fetchSemanticsNodes().isNotEmpty()
        }
        capture("12-time-picker")
        rule.onAllNodesWithText("انصراف").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب ساعت").fetchSemanticsNodes().isEmpty()
        }

        // Close the task sheet and reopen today's board for the other editors.
        rule.waitUntil(timeoutMillis = 4_000) {
            rule.onAllNodesWithText("ویرایش کار").fetchSemanticsNodes().isNotEmpty()
        }
        goBack()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText("ویرایش کار").fetchSemanticsNodes().isEmpty()
        }
        openTab("تقویم")
        rule.waitUntil(timeoutMillis = 8_000) {
            runCatching { rule.onNodeWithTag(TODAY_CELL_TEST_TAG).fetchSemanticsNode() }.isSuccess
        }
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("کارهای روز").fetchSemanticsNodes().isNotEmpty()
        }
        boardList().performScrollToNode(hasText("خاطره‌ها"))
        rule.waitForIdle()
        rule.onAllNodesWithText("افزودن خاطره").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("خاطره جدید").fetchSemanticsNodes().isNotEmpty()
        }
        capture("13-memory-editor")
        goBack()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("خاطره جدید").fetchSemanticsNodes().isEmpty()
        }
        // Back may have closed only the sheet or popped the whole board; make
        // sure today's board is the visible screen before scrolling it.
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithText("کارهای روز").fetchSemanticsNodes().isNotEmpty()
        }
        if (rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
            rule.waitUntil(timeoutMillis = 10_000) {
                rule.onAllNodesWithText("کارهای روز").fetchSemanticsNodes().isNotEmpty()
            }
        }
        boardList().performScrollToNode(hasText("سالگردها"))
        rule.waitForIdle()
        rule.onAllNodesWithText("افزودن سالگرد").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("سالگرد جدید").fetchSemanticsNodes().isNotEmpty()
        }
        capture("14-anniversary-editor")
    }

    @Test
    fun captureDarkTheme() {
        runBlocking {
            app.container.settingsRepository.setThemeMode(ir.timeir.ui.theme.ThemeMode.DARK)
        }
        rule.waitForIdle()
        Thread.sleep(500)
        capture("15-calendar-dark")

        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("کارهای روز").fetchSemanticsNodes().isNotEmpty()
        }
        capture("16-day-board-dark")

        runBlocking {
            app.container.settingsRepository.setThemeMode(ir.timeir.ui.theme.ThemeMode.SYSTEM)
        }
    }
}
