package ir.timeir

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.health.Mood
import ir.timeir.domain.health.Symptom
import ir.timeir.domain.planner.Anniversary
import ir.timeir.domain.planner.AnniversaryRecurrence
import ir.timeir.domain.planner.JournalAlign
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalBlockStyle
import ir.timeir.domain.planner.JournalFont
import ir.timeir.domain.planner.JournalInkStroke
import ir.timeir.domain.planner.JournalInkTool
import ir.timeir.domain.planner.JournalPage
import ir.timeir.domain.planner.JournalPaper
import ir.timeir.domain.planner.TaskColor
import ir.timeir.domain.planner.TaskItem
import ir.timeir.ui.calendar.GO_TO_DATE_TEST_TAG
import ir.timeir.ui.calendar.TODAY_CELL_TEST_TAG
import ir.timeir.ui.calendar.calendarDayTestTag
import ir.timeir.ui.health.HEALTH_SCREEN_TEST_TAG
import ir.timeir.ui.health.healthDayTestTag
import ir.timeir.ui.journal.JOURNAL_ADD_ITEM_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_DRAW_FAB_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_DRAW_TOOLBAR_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_INK_OVERLAY_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_INSERT_DIVIDER_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_INSERT_SHEET_TEST_TAG
import ir.timeir.ui.journal.JOURNAL_SCREEN_TEST_TAG
import ir.timeir.ui.navigation.CALENDAR_MENU_ITEM_TEST_TAG
import ir.timeir.ui.navigation.CALENDAR_NAV_TEST_TAG
import ir.timeir.ui.navigation.HEALTH_MENU_ITEM_TEST_TAG
import ir.timeir.ui.navigation.PRAYER_MENU_ITEM_TEST_TAG
import ir.timeir.ui.planner.TASK_EDITOR_DATE_TAG
import ir.timeir.ui.planner.TASK_EDITOR_TIME_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
    private val app: AzarApp get() = context as AzarApp
    private val shotsDir: File get() = File(context.getExternalFilesDir(null), "shots").apply { mkdirs() }

    private var stamp = 0L

    @Before
    fun seedDemoData() {
        runBlocking {
            val container = app.container
            container.settingsRepository.setOnboardingCompleted()
            container.settingsRepository.setDateNotificationEnabled(false)
            container.settingsRepository.setPrayerTimesEnabled(true)
            container.settingsRepository.setWomenHealthEnabled(true)
            container.settingsRepository.setPeriodReminderEnabled(true)
            container.settingsRepository.setPmsReminderEnabled(true)
            container.settingsRepository.setFertilityReminderEnabled(true)
            container.settingsRepository.setFontScale(1f)
            container.settingsRepository.setHighContrast(false)
            container.settingsRepository.setCalendarWidgetAlpha(0.82f)
            val repo = container.plannerRepository
            val old = repo.snapshot()
            old.tasks.forEach { repo.deleteTask(it.id) }
            old.journal.forEach { repo.deleteJournalPage(it.id) }
            old.anniversaries.forEach { repo.deleteAnniversary(it.id) }

            stamp = System.currentTimeMillis()
            val today = LocalDate.now()
            val todayJalali = JalaliDate.fromGregorian(today)

            val giftPhoto = savePhoto("task-gift-$stamp", 0)
            val sunsetA = savePhoto("journal-sunset-a-$stamp", 1)
            val sunsetB = savePhoto("journal-sunset-b-$stamp", 2)
            val cafe = savePhoto("journal-cafe-$stamp", 3)
            val park = savePhoto("journal-park-$stamp", 4)

            // Work tasks: one with a real logged time, one not started yet.
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "طراحی صفحهٔ فروشگاه",
                    note = "نسخهٔ موبایل و حالت تاریک",
                    time = LocalTime.of(9, 0),
                    reminder = true,
                    color = TaskColor.VIOLET,
                    work = true,
                    estimateMinutes = 180,
                    loggedMinutes = 95,
                    createdAt = 1,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "بازبینی قرارداد همکاری",
                    time = LocalTime.of(14, 0),
                    reminder = true,
                    color = TaskColor.SKY,
                    work = true,
                    estimateMinutes = 45,
                    createdAt = 2,
                ),
            )
            // Personal tasks.
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "خرید هدیه تولد",
                    note = "برای سارا، کادوی صورتی با کارت دست‌ساز",
                    time = LocalTime.of(17, 30),
                    reminder = true,
                    color = TaskColor.ROSE,
                    photoIds = listOf(giftPhoto),
                    createdAt = 3,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "تماس با مامان",
                    time = LocalTime.of(20, 0),
                    reminder = true,
                    color = TaskColor.MINT,
                    createdAt = 4,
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
                    createdAt = 5,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today,
                    title = "خرید نان",
                    note = "از نانوایی سر کوچه",
                    color = TaskColor.PEACH,
                    createdAt = 6,
                ),
            )
            repo.saveTask(
                TaskItem(
                    date = today.plusDays(1),
                    title = "جلسهٔ ارائه",
                    time = LocalTime.of(10, 0),
                    reminder = true,
                    color = TaskColor.VIOLET,
                    work = true,
                    estimateMinutes = 60,
                    createdAt = 7,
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
                    createdAt = 8,
                ),
            )

            repo.saveJournalPage(
                JournalPage(
                    date = today,
                    title = "غروب امروز",
                    paper = JournalPaper.LINED,
                    folder = "خاطرات روزانه",
                    tags = listOf("غروب", "خانه"),
                    favorite = true,
                    pinned = true,
                    blocks = listOf(
                        JournalBlock(
                            kind = JournalBlockKind.TEXT,
                            text = "امروز بالاخره آن صفحهٔ فروشگاه را تمام کردم و بعدش با دوست‌های خوبم رفتیم لبِ بام.",
                            font = JournalFont.LALEZAR,
                            fontSize = 22,
                            color = 0xFF4A3AA8,
                            align = JournalAlign.START,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.TEXT,
                            style = JournalBlockStyle.QUOTE,
                            text = "گاهی باید یک روز را فقط نفس کشید.",
                            fontSize = 18,
                            color = 0xFF2B2740,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.TEXT,
                            style = JournalBlockStyle.CHECKLIST,
                            text = "تکمیل صفحهٔ فروشگاه",
                            fontSize = 17,
                            color = 0xFF2B2740,
                            checked = true,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.TEXT,
                            style = JournalBlockStyle.CHECKLIST,
                            text = "خرید نان برای صبح",
                            fontSize = 17,
                            color = 0xFF2B2740,
                            checked = false,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.PHOTO,
                            mediaId = sunsetA,
                            caption = "غروب قشنگ امروز",
                            widthFraction = 0.78f,
                            rotation = -3f,
                            shadow = true,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.PHOTO,
                            mediaId = sunsetB,
                            caption = "همان آسمان، کمی بعدتر",
                            widthFraction = 0.55f,
                            rotation = 4f,
                            shadow = true,
                        ),
                    ),
                    createdAt = 10,
                ),
            )
            repo.saveJournalPage(
                JournalPage(
                    date = today,
                    title = "کافه و خنده",
                    paper = JournalPaper.DOTTED,
                    folder = "خاطرات روزانه",
                    tags = listOf("دوست‌ها"),
                    backgroundColor = 0xFFFFF5E1,
                    blocks = listOf(
                        JournalBlock(
                            kind = JournalBlockKind.TEXT,
                            text = "کافه‌نشینی و خنده‌های امروز؛ باید این روز را جایی بنویسم که یادم بماند.",
                            font = JournalFont.VAZIR,
                            fontSize = 17,
                            bold = true,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.PHOTO,
                            mediaId = cafe,
                            caption = "کافهٔ همیشگی",
                            widthFraction = 0.8f,
                            rotation = 2f,
                        ),
                    ),
                    createdAt = 11,
                ),
            )
            repo.saveJournalPage(
                JournalPage(
                    date = today.minusDays(3),
                    title = "پارک و بستنی",
                    paper = JournalPaper.GRID,
                    folder = "سفر",
                    tags = listOf("پارک", "طبیعت"),
                    favorite = true,
                    locked = true,
                    blocks = listOf(
                        JournalBlock(
                            kind = JournalBlockKind.PHOTO,
                            mediaId = park,
                            caption = "بستنی بعد از پیاده‌روی",
                            widthFraction = 0.6f,
                            rotation = -4f,
                        ),
                        JournalBlock(
                            kind = JournalBlockKind.INK,
                            ink = listOf(
                                JournalInkStroke(
                                    points = listOf(0.12f, 0.72f, 0.28f, 0.42f, 0.42f, 0.62f, 0.58f, 0.28f, 0.74f, 0.58f, 0.88f, 0.72f),
                                    color = 0xFF6D5DF6,
                                    width = 0.018f,
                                    opacity = 1f,
                                    tool = JournalInkTool.PEN,
                                ),
                                JournalInkStroke(
                                    points = listOf(0.2f, 0.22f, 0.5f, 0.24f, 0.82f, 0.2f),
                                    color = 0xFFE85C86,
                                    width = 0.04f,
                                    opacity = 0.4f,
                                    tool = JournalInkTool.HIGHLIGHTER,
                                ),
                            ),
                        ),
                    ),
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
            // Monthly anniversary (ماهگرد) on today's Jalali day, started three months ago.
            val monthlyStartMonth = ((todayJalali.month - 4 + 11) % 12) + 1
            val monthlyStartYear = if (todayJalali.month > 3) todayJalali.year else todayJalali.year - 1
            repo.saveAnniversary(
                Anniversary(
                    title = "ماهگرد شروع ورزش",
                    month = monthlyStartMonth,
                    day = todayJalali.day,
                    startYear = monthlyStartYear,
                    reminder = true,
                    recurrence = AnniversaryRecurrence.MONTHLY,
                    createdAt = 23,
                ),
            )
            // Women's health demo data: two periods 28 days apart; the latest
            // started 10 days ago, so today is cycle day 11 and inside the
            // fertile window (ovulation is in four days).
            val health = container.healthRepository
            health.snapshot().logs.forEach { health.deleteLog(it.date) }
            health.setProfile(28, 5)
            for (offset in listOf(38L, 37L, 36L, 35L, 34L)) {
                health.saveLog(HealthLog(date = today.minusDays(offset), flow = FlowLevel.HEAVY))
            }
            for (offset in listOf(10L, 9L, 8L, 7L)) {
                health.saveLog(
                    HealthLog(
                        date = today.minusDays(offset),
                        flow = if (offset == 10L || offset == 8L) FlowLevel.HEAVY else FlowLevel.MEDIUM,
                    ),
                )
            }
            health.saveLog(
                HealthLog(
                    date = today.minusDays(9),
                    flow = FlowLevel.MEDIUM,
                    symptoms = listOf(Symptom.CRAMPS, Symptom.FATIGUE),
                    mood = Mood.SENSITIVE,
                    note = "کمی خسته",
                ),
            )
            container.refreshDerivedState()
        }
        rule.waitUntil(timeoutMillis = 15_000) {
            runCatching { rule.onAllNodesWithText("تقویم").fetchSemanticsNodes().isNotEmpty() }
                .getOrDefault(false)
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

    /** Opens the calendar tab through its upward menu when prayer times are on. */
    private fun openCalendar() {
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitForIdle()
        Thread.sleep(200)
        val menu = rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes()
        if (menu.isNotEmpty()) {
            rule.onNodeWithTag(CALENDAR_MENU_ITEM_TEST_TAG).performClick()
            rule.waitForIdle()
        }
        Thread.sleep(300)
    }

    /** The vertical LazyColumn of the day board (not the horizontal page strip). */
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

    private fun openTodayBoard() {
        rule.waitUntil(timeoutMillis = 8_000) {
            runCatching { rule.onNodeWithTag(TODAY_CELL_TEST_TAG).fetchSemanticsNode() }.isSuccess
        }
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Pops detail screens until the calendar (or any main tab) is visible. */
    private fun backToCalendar() {
        repeat(5) {
            if (rule.onAllNodes(hasTestTag(TODAY_CELL_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()) {
                return
            }
            val onMainTab = rule.onAllNodes(hasTestTag(CALENDAR_NAV_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
            if (onMainTab) {
                openCalendar()
                return
            }
            goBack()
        }
        throw AssertionError("could not get back to the calendar")
    }

    @Test
    fun captureAllScreens() {
        capture("01-calendar")

        // Tapping another day selects it (blue) and updates the bottom card with
        // counts and events without leaving the calendar.
        val todayDate = LocalDate.now()
        val todayJalali = JalaliDate.fromGregorian(todayDate)
        val monthLength = JalaliDate(todayJalali.year, todayJalali.month, 1).monthLength
        val nextDay = todayJalali.day % monthLength + 1
        val selectedDate = JalaliDate(todayJalali.year, todayJalali.month, nextDay).toGregorian()
        rule.onNodeWithTag(calendarDayTestTag(selectedDate)).performClick()
        rule.waitForIdle()
        capture("01b-calendar-selected-day")

        // «برو به» opens the Jalali date picker for jumping to a chosen date.
        rule.onNodeWithTag(GO_TO_DATE_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب روز").fetchSemanticsNodes().isNotEmpty()
        }
        capture("01c-go-to-date-picker")
        rule.onAllNodesWithText("انصراف").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب روز").fetchSemanticsNodes().isEmpty()
        }
        // Select today again so the day-board flow opens today's board.
        rule.onNodeWithTag(TODAY_CELL_TEST_TAG).performClick()
        rule.waitForIdle()

        openTodayBoard()
        capture("02-day-board-top")

        boardList().performScrollToNode(hasText("دفتر خاطرات"))
        capture("03-day-board-journal")

        boardList().performScrollToNode(hasText("برنامه‌های کاری و درسی"))
        capture("04-day-board-tasks")

        backToCalendar()

        openTab("برنامه")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        capture("05-planner-work")

        rule.onAllNodesWithText("شخصی").onFirst().performClick()
        rule.waitForIdle()
        capture("06-planner-personal")

        rule.onAllNodesWithText("دفتر خاطرات").onFirst().performClick()
        rule.waitForIdle()
        Thread.sleep(500)
        capture("07-planner-journal")

        // The library's right-side navigation drawer: filters, folders, tags, trash.
        rule.onNodeWithContentDescription("باز کردن منو").performClick()
        rule.waitForIdle()
        Thread.sleep(500)
        capture("07b-journal-drawer")
        rule.onAllNodesWithText("همه یادداشت‌ها").onFirst().performClick()
        rule.waitForIdle()
        Thread.sleep(500)

        rule.onAllNodesWithText("سالگردها").onFirst().performClick()
        rule.waitForIdle()
        capture("08-planner-anniversaries")

        openTab("تنظیمات")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ظاهر").fetchSemanticsNodes().isNotEmpty()
        }
        capture("09-settings")
        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("شفافیت ویجت تقویم"))
        rule.waitForIdle()
        capture("09-settings-widgets")
        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("شهر اوقات شرعی"))
        rule.waitForIdle()
        capture("09-settings-prayer")
        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("یادآوری PMS"))
        rule.waitForIdle()
        capture("09-settings-health")
        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("گرفتن فایل پشتیبان"))
        rule.waitForIdle()
        capture("09-settings-backup")

        openTab("تبدیل تاریخ")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("نتیجه").fetchSemanticsNodes().isNotEmpty()
        }
        capture("10-converter")

        rule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasText("سن دقیق"))
        rule.waitForIdle()
        capture("11-age-calculator")

        // Work-task editor opened from the planner tab.
        openTab("برنامه")
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("برنامه‌ریز من").fetchSemanticsNodes().isNotEmpty()
        }
        // The tab state is restored, so make sure the work tab is selected.
        rule.onAllNodesWithText("کاری").onFirst().performClick()
        rule.waitForIdle()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("طراحی صفحهٔ فروشگاه").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("طراحی صفحهٔ فروشگاه").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ویرایش کار").fetchSemanticsNodes().isNotEmpty()
        }
        capture("12-work-task-editor")

        // Jalali date picker opened from the sheet.
        rule.onNodeWithTag(TASK_EDITOR_DATE_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انصراف").fetchSemanticsNodes().isNotEmpty()
        }
        capture("13-date-picker")
        rule.onAllNodesWithText("انصراف").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انصراف").fetchSemanticsNodes().isEmpty()
        }

        // Time picker opened from the sheet.
        rule.onNodeWithTag(TASK_EDITOR_TIME_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب ساعت").fetchSemanticsNodes().isNotEmpty()
        }
        capture("14-time-picker")
        rule.onAllNodesWithText("انصراف").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("انتخاب ساعت").fetchSemanticsNodes().isEmpty()
        }

        // Close the task sheet and head back to the calendar.
        goBack()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText("ویرایش کار").fetchSemanticsNodes().isEmpty()
        }
        openCalendar()
        openTodayBoard()

        // The free journal document, its insert-item sheet and the inline editor.
        boardList().performScrollToNode(hasText("دفتر خاطرات"))
        rule.waitForIdle()
        rule.onAllNodesWithText("نوشتن صفحه").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        // Give the asynchronous photo decode a moment so the collage is complete.
        Thread.sleep(700)
        capture("15-journal-book")

        rule.onNodeWithTag(JOURNAL_ADD_ITEM_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_INSERT_SHEET_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        capture("16-journal-insert-sheet")
        rule.onNodeWithTag(JOURNAL_INSERT_DIVIDER_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_INSERT_SHEET_TEST_TAG)).fetchSemanticsNodes().isEmpty()
        }

        // Drawing lives directly on the note page: the pen button turns the
        // sheet into a canvas with inline tools and no separate screen.
        rule.onNodeWithTag(JOURNAL_DRAW_FAB_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_DRAW_TOOLBAR_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        // Draw one short stroke directly on the page for the visual check.
        rule.onNodeWithTag(JOURNAL_INK_OVERLAY_TEST_TAG).performTouchInput {
            swipe(start = Offset(320f, 205f), end = Offset(560f, 192f), durationMillis = 300)
        }
        Thread.sleep(400)
        capture("16a-journal-ink")
        rule.onAllNodesWithText("تمام").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_DRAW_TOOLBAR_TEST_TAG)).fetchSemanticsNodes().isEmpty()
        }
        capture("16b-journal-editor")
        goBack()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isEmpty()
        }
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodesWithText("دفتر روز").fetchSemanticsNodes().isNotEmpty()
        }

        boardList().performScrollToNode(hasText("سالگردها و ماهگردها"))
        rule.waitForIdle()
        rule.onAllNodesWithText("افزودن سالگرد").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("سالگرد جدید").fetchSemanticsNodes().isNotEmpty()
        }
        capture("17-anniversary-editor")
        goBack()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("سالگرد جدید").fetchSemanticsNodes().isEmpty()
        }

        // Upward calendar menu and the prayer-times screen.
        backToCalendar()
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        capture("18-calendar-menu")
        rule.onAllNodes(hasTestTag(PRAYER_MENU_ITEM_TEST_TAG)).onFirst().performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("اوقات شرعی").fetchSemanticsNodes().isNotEmpty()
        }
        Thread.sleep(500)
        capture("19-prayer-times")

        // Women's health screen from the upward calendar menu.
        backToCalendar()
        rule.onNodeWithTag(CALENDAR_NAV_TEST_TAG).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(HEALTH_MENU_ITEM_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasTestTag(HEALTH_MENU_ITEM_TEST_TAG)).onFirst().performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodes(hasTestTag(HEALTH_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        capture("20-health")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("آمار چرخه‌ها"))
        rule.waitForIdle()
        capture("21-health-calendar")

        // Today's day-log dialog in the health calendar.
        val today = LocalDate.now()
        val todayTag = healthDayTestTag(today)
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(todayTag))
        rule.onNodeWithTag(todayTag).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ثبت روز").fetchSemanticsNodes().isNotEmpty()
        }
        capture("22-health-day-dialog")
        rule.onAllNodesWithText("انصراف").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("ثبت روز").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun captureDarkTheme() {
        runBlocking {
            app.container.settingsRepository.setThemeMode(ir.timeir.ui.theme.ThemeMode.DARK)
        }
        rule.waitForIdle()
        Thread.sleep(500)
        openCalendar()
        capture("23-calendar-dark")

        openTodayBoard()
        capture("24-day-board-dark")

        // Journal library and editor in dark mode (charcoal paper, readable ink).
        backToCalendar()
        openTab("برنامه")
        rule.waitForIdle()
        rule.onAllNodesWithText("دفتر خاطرات").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag(ir.timeir.ui.journal.JOURNAL_LIBRARY_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        capture("27-journal-dark")
        rule.onAllNodesWithText("غروب امروز").onFirst().performClick()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        // Give the asynchronous photo decode of the two-photo collage time to finish.
        Thread.sleep(1_500)
        capture("28-journal-editor-dark")
        goBack()
        rule.waitUntil(timeoutMillis = 8_000) {
            rule.onAllNodes(hasTestTag(JOURNAL_SCREEN_TEST_TAG)).fetchSemanticsNodes().isEmpty()
        }

        runBlocking {
            app.container.settingsRepository.setThemeMode(ir.timeir.ui.theme.ThemeMode.SYSTEM)
        }
    }

    @Test
    fun captureCuteCalendarWidgetPreview() {
        val parent = FrameLayout(context)
        val view = LayoutInflater.from(context).inflate(R.layout.widget_preview_cute_calendar, parent, false)
        val widthPx = 660
        val heightPx = 360
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, widthPx, heightPx)
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // Soft pastel wallpaper-like backdrop so the translucent card is visible.
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
            intArrayOf(0xFFF3E8FF.toInt(), 0xFFFFE4EC.toInt(), 0xFFE8F3FF.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), paint)
        view.draw(canvas)
        File(shotsDir, "29-widget-cute-preview.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    private fun renderRemoteViews(remoteViews: RemoteViews, name: String): View {
        val parent = FrameLayout(context)
        val view = remoteViews.apply(context, parent)
        val widthPx = context.resources.displayMetrics.widthPixels
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(
            view.measuredWidth.coerceAtLeast(1),
            view.measuredHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        // Soft notification-card background similar to the system shade.
        canvas.drawColor(0xFFF2EDF8.toInt())
        view.draw(canvas)
        File(shotsDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return view
    }

    @Test
    fun captureDateNotificationCustomViews() {
        runBlocking {
            app.container.settingsRepository.setDateNotificationEnabled(true)
        }
        rule.waitForIdle()
        val notification = runBlocking { app.container.dateNotification.build() }
        assertNotNull("the ongoing date notification should build", notification)
        val collapsed = notification!!.contentView
        val expanded = notification.bigContentView
        assertNotNull("collapsed custom view", collapsed)
        assertNotNull("expanded custom view", expanded)

        val density = context.resources.displayMetrics.density
        val collapsedView = renderRemoteViews(collapsed!!, "25-notification-collapsed.png")
        val collapsedIcon = collapsedView.findViewById<View>(R.id.notification_date_icon)
        assertNotNull("collapsed day-number icon", collapsedIcon)
        val collapsedWidth = collapsedIcon.width
        assertTrue(
            "collapsed icon should be at least 52dp (was ${collapsedWidth}px)",
            collapsedWidth >= (52f * density).toInt() - 1,
        )

        val expandedView = renderRemoteViews(expanded!!, "26-notification-expanded.png")
        val expandedIcon = expandedView.findViewById<View>(R.id.notification_date_icon)
        assertNotNull("expanded day-number icon", expandedIcon)
        val expandedWidth = expandedIcon.width
        assertTrue(
            "expanded icon should be at least 60dp (was ${expandedWidth}px)",
            expandedWidth >= (60f * density).toInt() - 1,
        )
    }
}
