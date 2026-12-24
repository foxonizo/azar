package ir.azar.di

import android.content.Context
import ir.azar.backup.AppBackupManager
import ir.azar.data.CitiesRepository
import ir.azar.data.EventsRepository
import ir.azar.data.HealthRepository
import ir.azar.data.PhotoStore
import ir.azar.data.PlannerRepository
import ir.azar.data.PrayerTimesProvider
import ir.azar.data.SettingsRepository
import ir.azar.domain.prayer.AdhanPrayerTimesCalculator
import ir.azar.notification.DateNotification
import ir.azar.notification.NotificationChannels
import ir.azar.notification.ReminderNotifier
import ir.azar.reminder.ReminderDelivery
import ir.azar.reminder.ReminderScheduler
import ir.azar.widget.WidgetUpdater

/**
 * Manual dependency container. A single [AppContainer] is owned by
 * [ir.azar.AzarApp] and shared across activities, receivers and the Glance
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
