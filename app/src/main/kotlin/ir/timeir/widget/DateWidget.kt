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
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import ir.timeir.R
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits

/**
 * Small (2x1) widget: today's weekday, Jalali date and year.
 */
class DateWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = WidgetData.today().jalali
        val openApp = openAppAction(context)
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(widgetBackground())
                    .cornerRadius(16.dp)
                    .padding(10.dp)
                    .clickable(openApp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                Text(
                    text = today.weekday.persianName,
                    style = TextStyle(color = onBackgroundMuted(), fontSize = 13.sp),
                )
                Text(
                    text = DateFormatters.jalaliDayMonth(today),
                    style = TextStyle(
                        color = brand(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
                Text(
                    text = PersianDigits.toPersian(today.year),
                    style = TextStyle(color = onBackgroundMuted(), fontSize = 11.sp),
                )
            }
        }
    }
}

class DateWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DateWidget()
}

// Shared widget colors. Day/night providers keep widgets legible in dark mode.
internal fun widgetBackground() = ColorProvider(
    day = Color(0xFFFFFFFF),
    night = Color(0xFF171A1D),
)

internal fun brand() = ColorProvider(
    day = Color(0xFF0E7490),
    night = Color(0xFF63C5DB),
)

internal fun onBackground() = ColorProvider(
    day = Color(0xFF1A1C1D),
    night = Color(0xFFE4E6E8),
)

internal fun onBackgroundMuted() = ColorProvider(
    day = Color(0xFF5A6266),
    night = Color(0xFFB6BEC2),
)

internal fun holiday() = ColorProvider(
    day = Color(0xFFD32F2F),
    night = Color(0xFFF2B8B5),
)
