package ir.timeir.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.defaultWeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.dp
import androidx.glance.unit.sp
import ir.timeir.MainActivity
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.PersianDigits
import java.time.LocalDate

/**
 * Large (4x4) widget: a month grid with today highlighted and Fridays in red.
 */
class MonthWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = JalaliDate.fromGregorian(LocalDate.now())
        val grid = WidgetData.monthGrid(today.year, today.month)
        val title = "${CalendarNames.jalaliMonths[grid.month - 1]} ${PersianDigits.toPersian(grid.year)}"

        val cells: List<Int?> = buildList {
            repeat(grid.leadingBlanks) { add(null) }
            for (d in 1..grid.daysInMonth) add(d)
            while (size < 42) add(null)
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(widgetBackground())
                    .cornerRadius(16.dp)
                    .padding(12.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = TextStyle(color = brand(), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    for (label in WEEKDAY_HEADERS) {
                        Text(
                            text = label,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(
                                color = onBackgroundMuted(),
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                for (row in 0 until 6) {
                    Row(modifier = GlanceModifier.fillMaxWidth().height(24.dp)) {
                        for (col in 0 until 7) {
                            val day = cells[row * 7 + col]
                            val isToday = day == today.day
                            val isFriday = col == 6
                            Box(
                                modifier = GlanceModifier.defaultWeight(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day != null) {
                                    Text(
                                        text = PersianDigits.toPersian(day),
                                        style = TextStyle(
                                            color = when {
                                                isToday -> brand()
                                                isFriday -> holiday()
                                                else -> onBackground()
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private val WEEKDAY_HEADERS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    }
}

class MonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthWidget()
}
