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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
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
import ir.timeir.R
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits

/**
 * Medium (4x2) widget: today's date plus the next prayer and its time.
 */
class NextPrayerWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = WidgetData.today().jalali
        val next = WidgetData.nextPrayer(context)

        val dateLine = "${today.weekday.persianName} ${DateFormatters.jalaliDayMonth(today)}"
        val nextTitle = next?.first?.persianName
        val nextTime = next?.let { DateFormatters.time(it.second.hour, it.second.minute) }
        val nextLabel = context.getString(R.string.prayer_next)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(widgetBackground())
                    .cornerRadius(16.dp)
                    .padding(14.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = dateLine,
                    style = TextStyle(
                        color = brand(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = PersianDigits.toPersian(today.year) + " · " +
                        DateFormatters.gregorian(today.toGregorian()),
                    style = TextStyle(color = onBackgroundMuted(), fontSize = 12.sp),
                )
                Spacer(modifier = GlanceModifier.height(12.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Text(
                            text = if (nextTitle != null) "$nextLabel: $nextTitle" else nextLabel,
                            style = TextStyle(color = onBackground(), fontSize = 14.sp),
                        )
                        Text(
                            text = nextTime ?: "—",
                            style = TextStyle(
                                color = brand(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Start,
                            ),
                        )
                    }
                }
            }
        }
    }
}

class NextPrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextPrayerWidget()
}
