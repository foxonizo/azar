package ir.timeir.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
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
import androidx.glance.color.ColorProvider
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
import ir.timeir.AzarApp
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import kotlinx.coroutines.flow.first

/**
 * Cute, translucent 4x3 calendar widget. The right side (start in RTL) is a
 * compact month grid with today highlighted; the left side lists today's
 * official events and anniversaries. All colours are day/night providers so the
 * widget follows Android's system theme, and the background opacity is read
 * from the user's «شفافیت ویجت تقویم» setting (0.2..1.0).
 */
class TransparentCalendarWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = WidgetData.today().jalali
        val grid = WidgetData.monthGrid(today.year, today.month)
        val markers = WidgetData.monthMarkers(context, today.year, today.month)
        val occasions = WidgetData.todayOccasions(context)
        val alpha = (context.applicationContext as AzarApp).container
            .settingsRepository.settings.first().calendarWidgetAlpha
            .coerceIn(0.2f, 1f)

        val title = "${CalendarNames.jalaliMonths[grid.month - 1]} ${PersianDigits.toPersian(grid.year)}"
        val weekdayHeaders = context.resources.getStringArray(R.array.weekday_short)
        val openApp = openAppAction(context)
        val cells: List<Int?> = buildList {
            repeat(grid.leadingBlanks) { add(null) }
            for (day in 1..grid.daysInMonth) add(day)
            while (size < 42) add(null)
        }
        val todayLine = "${context.getString(R.string.widget_cute_today)} · " +
            DateFormatters.jalaliDayMonth(today)
        val events = occasions.events.take(2)
        val anniversaries = occasions.anniversaries.take(2)

        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(cuteCardBackground(alpha))
                    .cornerRadius(26.dp)
                    .padding(10.dp)
                    .clickable(openApp),
                verticalAlignment = Alignment.Top,
            ) {
                // Calendar column (right side in RTL).
                Column(
                    modifier = GlanceModifier.defaultWeight().padding(end = 6.dp),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Text(
                        text = title,
                        style = TextStyle(
                            color = brand(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        for (label in weekdayHeaders) {
                            Text(
                                text = label,
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(
                                    color = onBackgroundMuted(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                ),
                            )
                        }
                    }
                    Spacer(modifier = GlanceModifier.height(1.dp))
                    for (row in 0 until 6) {
                        Row(modifier = GlanceModifier.fillMaxWidth().height(20.dp)) {
                            for (col in 0 until 7) {
                                val day = cells[row * 7 + col]
                                val isToday = day == today.day
                                val isFriday = col == 6
                                Box(
                                    modifier = GlanceModifier.defaultWeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (day != null) {
                                        if (isToday) {
                                            Box(
                                                modifier = GlanceModifier
                                                    .size(18.dp)
                                                    .background(brand())
                                                    .cornerRadius(9.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = PersianDigits.toPersian(day),
                                                    style = TextStyle(
                                                        color = onBrand(),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Center,
                                                    ),
                                                )
                                            }
                                        } else {
                                            Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                                                Text(
                                                    text = PersianDigits.toPersian(day),
                                                    style = TextStyle(
                                                        color = if (isFriday) holiday() else onBackground(),
                                                        fontSize = 10.sp,
                                                        textAlign = TextAlign.Center,
                                                    ),
                                                )
                                                Row(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                                                    if (day in markers.taskDays) CuteDot(brand())
                                                    if (day in markers.journalDays) CuteDot(journalDot())
                                                    if (day in markers.anniversaryDays) CuteDot(anniversaryDot())
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Events & anniversaries column (left side in RTL).
                Column(
                    modifier = GlanceModifier.defaultWeight().padding(start = 6.dp),
                ) {
                    Text(
                        text = todayLine,
                        style = TextStyle(
                            color = brand(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    if (events.isEmpty() && anniversaries.isEmpty()) {
                        Text(
                            text = context.getString(R.string.widget_cute_no_occasions),
                            style = TextStyle(
                                color = onBackgroundMuted(),
                                fontSize = 10.sp,
                            ),
                        )
                    } else {
                        if (events.isNotEmpty()) {
                            Text(
                                text = context.getString(R.string.widget_cute_events),
                                style = TextStyle(
                                    color = onBackgroundMuted(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            for (event in events) {
                                Row(
                                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
                                    verticalAlignment = Alignment.Vertical.CenterVertically,
                                ) {
                                    CuteDot(brand())
                                    Spacer(modifier = GlanceModifier.size(4.dp))
                                    Text(
                                        text = event,
                                        style = TextStyle(color = onBackground(), fontSize = 10.sp),
                                    )
                                }
                            }
                        }
                        if (anniversaries.isNotEmpty()) {
                            if (events.isNotEmpty()) Spacer(modifier = GlanceModifier.height(3.dp))
                            Text(
                                text = context.getString(R.string.widget_cute_anniversaries),
                                style = TextStyle(
                                    color = onBackgroundMuted(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            for (item in anniversaries) {
                                Row(
                                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
                                    verticalAlignment = Alignment.Vertical.CenterVertically,
                                ) {
                                    CuteDot(anniversaryDot())
                                    Spacer(modifier = GlanceModifier.size(4.dp))
                                    Text(
                                        text = item,
                                        style = TextStyle(color = onBackground(), fontSize = 10.sp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun cuteCardBackground(alpha: Float) = ColorProvider(
    day = Color(0xFFFFFFFF).copy(alpha = alpha),
    night = Color(0xFF1B1829).copy(alpha = alpha),
)

private fun onBrand() = ColorProvider(
    day = Color(0xFFFFFFFF),
    night = Color(0xFF2A1D7A),
)

@androidx.compose.runtime.Composable
private fun CuteDot(color: androidx.glance.unit.ColorProvider) {
    Box(
        modifier = GlanceModifier
            .size(4.dp)
            .background(color)
            .cornerRadius(2.dp),
    ) {}
}

class TransparentCalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TransparentCalendarWidget()
}
