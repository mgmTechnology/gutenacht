package de.gutenacht

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import de.gutenacht.data.repository.PreferencesRepo
import de.gutenacht.domain.AudioController
import de.gutenacht.system.AlarmScheduler
import de.gutenacht.system.Notifications
import de.gutenacht.system.PlanScheduler
import de.gutenacht.system.TimerController
import de.gutenacht.system.WakeScheduler

/** Manueller DI-Container. */
class AppContainer(context: Context) {
    val repo = PreferencesRepo(context)
    val audio = AudioController(context)
    val scheduler = AlarmScheduler(context)
    val timer = TimerController(context, repo, audio, scheduler)
    val plan = PlanScheduler(context)
    val wake = WakeScheduler(context)
}

class GuteNachtApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Ton und Vibration übernimmt der RingService selbst.
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                Notifications.CHANNEL_ALARM,
                getString(R.string.wake_title),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                Notifications.CHANNEL_EVENTS,
                getString(R.string.channel_events),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                Notifications.CHANNEL,
                getString(R.string.channel_timer),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }
}

val Context.container: AppContainer get() = (applicationContext as GuteNachtApp).container
