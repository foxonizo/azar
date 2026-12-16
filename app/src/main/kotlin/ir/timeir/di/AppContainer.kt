package ir.timeir.di

import android.content.Context
import ir.timeir.backup.AppBackupManager
import ir.timeir.data.CitiesRepository
import ir.timeir.data.EventsRepository
import ir.timeir.data.HealthRepository
import ir.timeir.data.PhotoStore
import ir.timeir.data.PlannerRepository
import ir.timeir.data.PrayerTimesProvider
import ir.timeir.data.SettingsRepository
import ir.timeir.domain.prayer.AdhanPrayerTimesCalculator
import ir.timeir.notification.DateNotification
import ir.timeir.notification.NotificationChannels
import ir.timeir.notification.ReminderNotifier
import ir.timeir.reminder.ReminderDelivery
import ir.timeir.reminder.ReminderScheduler
import ir.timeir.widget.WidgetUpdater

/**
 * Manual dependency container. A single [AppContainer] is owned by
 * [ir.timeir.AzarApp] and shared across activities, receivers and the Glance
 * widgets. Manual DI was chosen over Hilt to keep the build simple (no KSP) and
 * because the framework components (receivers, Glance widgets) already need
 * programmatic access to shared instances; see DECISIONS.md.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext

    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val eventsRepository: EventsRepository = EventsRepository(appContext)
    val citiesRepository: CitiesRepository = CitiesRepository(appContext)
    val photoStore: PhotoStore = PhotoStore(appContext)
    val plannerRepository: PlannerRepository = PlannerRepository(appContext, photoStore)
    val healthRepository: HealthRepository = HealthRepository(appContext)
    val prayerTimesProvider: PrayerTimesProvider = PrayerTimesProvider(AdhanPrayerTimesCalculator())

    val reminderScheduler: ReminderScheduler =
        ReminderScheduler(appContext, plannerRepository, settingsRepository, healthRepository)
    val reminderDelivery: ReminderDelivery =
        ReminderDelivery(appContext, plannerRepository, settingsRepository, healthRepository)

    val dateNotification: DateNotification = DateNotification(
        appContext, settingsRepository, eventsRepository, plannerRepository,
    )

    val widgetUpdater: WidgetUpdater = WidgetUpdater(appContext)
    val backupManager: AppBackupManager = AppBackupManager(appContext)

    /**
     * Recomputes everything derived from user data and settings: scheduled
     * reminders, the ongoing date notification and all three widgets. Called on
     * app start, from maintenance/alarm receivers, after onboarding and after
     * every planner or settings change, so nothing shows stale values.
     */
    suspend fun refreshDerivedState() {
        plannerRepository.purgeExpiredTrash()
        reminderScheduler.rescheduleAll()
        dateNotification.update()
        widgetUpdater.updateAll()
    }

    /**
     * Posts an immediate reminder notification (used by the Settings test
     * button). Returns false when notifications are not allowed, so the UI can
     * tell the user why nothing appeared.
     */
    fun sendTestReminder(): Boolean {
        if (!NotificationChannels.canPost(appContext)) return false
        ReminderNotifier.notifyTest(appContext)
        return true
    }
}
