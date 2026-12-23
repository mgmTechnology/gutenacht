package de.gutenacht.system

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import de.gutenacht.R
import de.gutenacht.container
import de.gutenacht.ui.RingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Klingelt, bis der Wecker ausgeschaltet oder verschoben wird, höchstens zehn Minuten. */
class RingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var session: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> ring(
                snoozed = intent.getBooleanExtra(EXTRA_SNOOZED, false),
                test = intent.getBooleanExtra(EXTRA_TEST, false),
            )
            ACTION_SNOOZE -> scope.launch {
                container.wake.snooze(container.repo.currentSettings().wake.snoozeMinutes)
                finishRinging()
            }
            else -> finishRinging()
        }
        return START_NOT_STICKY
    }

    private fun ring(snoozed: Boolean, test: Boolean) {
        ServiceCompat.startForeground(
            this,
            Notifications.ID_RING,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            },
        )
        ringing.value = true
        session?.cancel()
        session = scope.launch {
            val wake = container.repo.currentSettings().wake
            if (!test) {
                // Nur ein Wecker mit Ton beendet die Stille; reine Vibration braucht das nicht.
                if (wake.sound) {
                    container.timer.stop()
                    TimerService.start(this@RingService, TimerService.ACTION_SHOW)
                }
                if (!snoozed) {
                    if (wake.days.isEmpty()) {
                        container.repo.updateSettings { it.copy(wake = it.wake.copy(enabled = false)) }
                    } else {
                        container.wake.apply(wake)
                    }
                }
            }
            if (wake.sound) startSound() else stopSound()
            if (wake.vibrate || !wake.sound) startVibration()
            // Lautstärke über 30 Sekunden anheben.
            for (step in 1..10) {
                player?.setVolume(step / 10f, step / 10f)
                delay(3_000)
            }
            delay(MAX_RING_MS - 30_000)
            Notifications.showMissedAlarm(this@RingService)
            finishRinging()
        }
    }

    private fun startSound() {
        stopSound()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        // Fällt der Weckton aus (z. B. Datei gelöscht), den Klingelton nehmen.
        for (type in listOf(RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE)) {
            val candidate = MediaPlayer()
            try {
                candidate.setAudioAttributes(attributes)
                candidate.setDataSource(this, RingtoneManager.getDefaultUri(type))
                candidate.isLooping = true
                candidate.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
                candidate.prepare()
                candidate.setVolume(0.1f, 0.1f)
                candidate.start()
                player = candidate
                return
            } catch (e: Exception) {
                Log.w("RingService", "Ton nicht abspielbar", e)
                candidate.release()
            }
        }
    }

    private fun startVibration() {
        // Als Wecker kennzeichnen, sonst kann das System die Vibration unterdrücken.
        val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java)
            .vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 700), 0), alarm)
    }

    private fun stopSound() {
        player?.release()
        player = null
        getSystemService(Vibrator::class.java).cancel()
    }

    private fun finishRinging() {
        session?.cancel()
        stopSound()
        ringing.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(): Notification {
        val screen = PendingIntent.getActivity(
            this,
            20,
            Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(action: String, request: Int) = PendingIntent.getService(
            this,
            request,
            intent(this, action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, Notifications.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_clock)
            .setContentTitle(getString(R.string.wake_title))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
            .addAction(0, getString(R.string.wake_snooze), action(ACTION_SNOOZE, 21))
            .addAction(0, getString(R.string.wake_off), action(ACTION_DISMISS, 22))
            .build()
    }

    override fun onDestroy() {
        stopSound()
        ringing.value = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_RING = "ring"
        const val ACTION_SNOOZE = "snooze"
        const val ACTION_DISMISS = "dismiss"
        private const val EXTRA_SNOOZED = "snoozed"
        private const val EXTRA_TEST = "test"
        private const val MAX_RING_MS = 10 * 60_000L

        private val ringing = MutableStateFlow(false)
        val isRinging = ringing.asStateFlow()

        fun intent(context: Context, action: String): Intent =
            Intent(context, RingService::class.java).setAction(action)

        fun ring(context: Context, snoozed: Boolean = false, test: Boolean = false): Boolean = try {
            ContextCompat.startForegroundService(
                context,
                intent(context, ACTION_RING).putExtra(EXTRA_SNOOZED, snoozed).putExtra(EXTRA_TEST, test),
            )
            true
        } catch (e: IllegalStateException) {
            Log.w("RingService", "Start abgelehnt", e)
            false
        }
    }
}
