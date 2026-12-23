package de.gutenacht.domain

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import de.gutenacht.data.model.MuteMode

/** Kapselt AudioManager und NotificationManager. Kann SecurityException werfen. */
class AudioController(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    fun hasPolicyAccess(): Boolean = notifications.isNotificationPolicyAccessGranted

    fun snapshot() = AudioSnapshot(
        audio.ringerMode,
        notifications.currentInterruptionFilter,
        audio.getStreamVolume(AudioManager.STREAM_MUSIC),
    )

    fun apply(mode: MuteMode, muteMedia: Boolean) {
        when (mode) {
            MuteMode.SILENT -> audio.ringerMode = AudioManager.RINGER_MODE_SILENT
            MuteMode.VIBRATE -> audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            // "Nur Wecker": keine Anrufe, Hinweise oder Systemtöne, keine Vibration.
            // Nur einschalten, wenn DND aus ist. Sonst bliebe ab Android 15 eine
            // app-eigene Regel aktiv, nachdem das DND des Nutzers endet.
            MuteMode.DND ->
                if (notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                }
        }
        if (muteMedia) audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
    }

    /** Reihenfolge: erst DND, dann Klingelmodus, da DND den Klingelmodus beeinflussen kann. */
    fun restore(change: AudioChange) {
        change.interruptionFilter
            ?.takeIf { it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN }
            ?.let(notifications::setInterruptionFilter)
        change.ringerMode?.let { audio.ringerMode = it }
        change.mediaVolume?.let { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
    }
}
