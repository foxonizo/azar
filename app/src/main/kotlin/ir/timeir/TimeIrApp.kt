package ir.timeir

import android.app.Application
import ir.timeir.di.AppContainer
import ir.timeir.notification.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TimeIrApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.ensure(this)
        appScope.launch {
            // On launch, make sure alarms and the date notification are current.
            container.alarmScheduler.rescheduleAll()
            container.dateNotification.update()
        }
    }
}
