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
                    .cornerRadius(20.dp)
                    .padding(10.dp)
                    .clickable(openApp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                Text(
                    text = today.weekday.persianName,
                    style = TextStyle(color = onBackgroundMuted(), fontSize = 14.sp),
                )
                Text(
                    text = DateFormatters.jalaliDayMonth(today),
                    style = TextStyle(
                        color = brand(),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
                Text(
                    text = PersianDigits.toPersian(today.year),
                    style = TextStyle(color = onBackgroundMuted(), fontSize = 12.sp),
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
    night = Color(0xFF1B1829),
)

internal fun brand() = ColorProvider(
    day = Color(0xFF6D5DF6),
    night = Color(0xFFB9AEFF),
)

internal fun onBackground() = ColorProvider(
    day = Color(0xFF26243A),
    night = Color(0xFFEAE6F5),
)

internal fun onBackgroundMuted() = ColorProvider(
    day = Color(0xFF625D7C),
    night = Color(0xFFC6C0DA),
)

internal fun holiday() = ColorProvider(
    day = Color(0xFFE5484D),
    night = Color(0xFFFFB4AB),
)

internal fun journalDot() = ColorProvider(
    day = Color(0xFFE85C86),
    night = Color(0xFFFF9DB8),
)

internal fun anniversaryDot() = ColorProvider(
    day = Color(0xFFE08A2C),
    night = Color(0xFFFFC285),
)
