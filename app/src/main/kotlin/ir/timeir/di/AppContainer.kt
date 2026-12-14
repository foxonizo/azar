package ir.timeir.di

import android.content.Context
import ir.timeir.alarm.AlarmScheduler
import ir.timeir.data.CitiesRepository
import ir.timeir.data.EventsRepository
import ir.timeir.data.PrayerTimesProvider
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.prayer.AdhanPrayerTimesCalculator
import ir.timeir.domain.prayer.PrayerTimesCalculator
import ir.timeir.notification.DateNotification
import ir.timeir.widget.WidgetUpdater

/**
 * Manual dependency container. A single [AppContainer] is owned by
 * [ir.timeir.TimeIrApp] and shared across activities, receivers, the service and
 * the widgets. Manual DI was chosen over Hilt to keep the build simple (no KSP)
 * and because the framework components (receivers, service, Glance widgets)
 * already need programmatic access to shared instances; see DECISIONS.md.
 */
class AppContainer(context: Context) {

    val settingsRepository: SettingsRepository = SettingsRepository(context.applicationContext)
    val citiesRepository: CitiesRepository = CitiesRepository(context.applicationContext)
    val eventsRepository: EventsRepository = EventsRepository(context.applicationContext)

    val prayerTimesCalculator: PrayerTimesCalculator = AdhanPrayerTimesCalculator()
    val prayerTimesProvider: PrayerTimesProvider = PrayerTimesProvider(prayerTimesCalculator)

    val alarmScheduler: AlarmScheduler = AlarmScheduler(
        context.applicationContext, settingsRepository, citiesRepository, prayerTimesProvider,
    )

    val dateNotification: DateNotification = DateNotification(
        context.applicationContext, settingsRepository, eventsRepository, citiesRepository, prayerTimesProvider,
    )

    val widgetUpdater: WidgetUpdater = WidgetUpdater(context.applicationContext)

    /**
     * Recomputes everything that depends on settings (alarm times, the ongoing
     * date notification and all three widgets). Called after any setting that
     * changes the computed prayer times, so the UI, the notification, the
     * widgets and the scheduled alarms never disagree.
     */
    suspend fun refreshDerivedState() {
        alarmScheduler.rescheduleAll()
        dateNotification.update()
        widgetUpdater.updateAll()
    }
}
