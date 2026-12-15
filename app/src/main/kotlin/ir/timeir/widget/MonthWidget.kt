package ir.timeir.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.PersianDigits
import java.time.LocalDate

/**
 * Large (4x4) widget: the current month grid with today highlighted, Fridays in
 * red and small colored dots for days that have tasks, memories or anniversaries.
 */
class MonthWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = JalaliDate.fromGregorian(LocalDate.now())
        val grid = WidgetData.monthGrid(today.year, today.month)
        val markers = WidgetData.monthMarkers(context, today.year, today.month)
        val title = "${CalendarNames.jalaliMonths[grid.month - 1]} ${PersianDigits.toPersian(grid.year)}"
        val openApp = openAppAction(context)

        val cells: List<Int?> = buildList {
            repeat(grid.leadingBlanks) { add(null) }
            for (d in 1..grid.daysInMonth) add(d)
            while (size < 42) add(null)
        }
        val weekdayHeaders = context.resources.getStringArray(ir.timeir.R.array.weekday_short)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(widgetBackground())
                    .cornerRadius(20.dp)
                    .padding(12.dp)
                    .clickable(openApp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = TextStyle(color = brand(), fontSize = 17.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    for (label in weekdayHeaders) {
                        Text(
                            text = label,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(
                                color = onBackgroundMuted(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.height(2.dp))
                for (row in 0 until 6) {
                    Row(modifier = GlanceModifier.fillMaxWidth().height(26.dp)) {
                        for (col in 0 until 7) {
                            val day = cells[row * 7 + col]
                            val isToday = day == today.day
                            val isFriday = col == 6
                            Box(
                                modifier = GlanceModifier.defaultWeight(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (day != null) {
                                    Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                                        Text(
                                            text = PersianDigits.toPersian(day),
                                            style = TextStyle(
                                                color = when {
                                                    isToday -> brand()
                                                    isFriday -> holiday()
                                                    else -> onBackground()
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                                textAlign = TextAlign.Center,
                                            ),
                                        )
                                        Row(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                                            if (day in markers.taskDays) Dot(brand())
                                            if (day in markers.journalDays) Dot(journalDot())
                                            if (day in markers.anniversaryDays) Dot(anniversaryDot())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Dot(color: ColorProvider) {
    Box(
        modifier = GlanceModifier
            .size(4.dp)
            .background(color)
            .cornerRadius(2.dp),
    ) {}
}

class MonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthWidget()
}
