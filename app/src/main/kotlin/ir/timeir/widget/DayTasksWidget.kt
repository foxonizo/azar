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
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import ir.timeir.R
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits

private const val MAX_WIDGET_TASKS = 3

/**
 * Medium (4x2) widget: today's Shamsi date and the day's open tasks, with a
 * small line about memories and anniversaries when there are any.
 */
class DayTasksWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = WidgetData.today().jalali
        val plan = WidgetData.todayPlan(context)
        val open = plan.tasks.filter { !it.done }
        val openApp = openAppAction(context)

        val dateLine = "${today.weekday.persianName} ${DateFormatters.jalaliDayMonth(today)}"
        val extra = buildList {
            if (plan.memoriesCount > 0) {
                add(context.getString(R.string.notification_memories, PersianDigits.toPersian(plan.memoriesCount)))
            }
            plan.anniversaries.forEach { add(context.getString(R.string.notification_anniversary, it)) }
        }.joinToString("  ·  ")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(widgetBackground())
                    .cornerRadius(20.dp)
                    .padding(14.dp)
                    .clickable(openApp),
            ) {
                Text(
                    text = dateLine,
                    style = TextStyle(color = brand(), fontSize = 19.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                if (open.isEmpty()) {
                    Text(
                        text = context.getString(if (plan.tasks.isEmpty()) R.string.widget_today_tasks_empty else R.string.notification_tasks_all_done),
                        style = TextStyle(color = onBackgroundMuted(), fontSize = 14.sp),
                    )
                } else {
                    for (task in open.take(MAX_WIDGET_TASKS)) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 1.dp),
                            verticalAlignment = Alignment.Vertical.CenterVertically,
                        ) {
                            Text(
                                text = "• ${task.title}",
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(color = onBackground(), fontSize = 14.sp),
                            )
                            task.time?.let { time ->
                                Text(
                                    text = DateFormatters.time(time.hour, time.minute),
                                    style = TextStyle(color = brand(), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                    if (open.size > MAX_WIDGET_TASKS) {
                        Text(
                            text = context.getString(
                                R.string.widget_today_tasks_more,
                                PersianDigits.toPersian(open.size - MAX_WIDGET_TASKS),
                            ),
                            style = TextStyle(color = onBackgroundMuted(), fontSize = 12.sp),
                        )
                    }
                }
                if (extra.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = extra,
                        style = TextStyle(color = anniversaryDot(), fontSize = 12.sp),
                    )
                }
            }
        }
    }
}

class DayTasksWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayTasksWidget()
}
