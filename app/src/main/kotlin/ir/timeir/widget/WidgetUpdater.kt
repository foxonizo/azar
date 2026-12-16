package ir.timeir.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

/**
 * Triggers a refresh of all three widget types. Called after midnight and when
 * planner data or settings change.
 */
class WidgetUpdater(private val context: Context) {

    suspend fun updateAll() {
        DateWidget().updateAll(context)
        DayTasksWidget().updateAll(context)
        MonthWidget().updateAll(context)
        TransparentCalendarWidget().updateAll(context)
    }
}
