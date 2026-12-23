package de.gutenacht.domain

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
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

    fun apply(mode: MuteMode, muteMedia: Boolean, priorityChats: Boolean) {
        when (mode) {
            MuteMode.SILENT -> audio.ringerMode = AudioManager.RINGER_MODE_SILENT
            MuteMode.VIBRATE -> audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            // "Nur Wecker": keine Anrufe, Hinweise oder Systemtöne, keine Vibration.
            // Nur einschalten, wenn DND aus ist. Sonst bliebe ab Android 15 eine
            // app-eigene Regel aktiv, nachdem das DND des Nutzers endet.
            MuteMode.DND ->
                if (notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    // Erst ab Android 15 gilt die Richtlinie nur für die eigene Regel und
                    // verändert nicht die Einstellungen des Nutzers.
                    if (priorityChats && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        notifications.notificationPolicy = priorityChatsPolicy()
                        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    } else {
                        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                    }
                }
        }
        if (muteMedia) audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
    }

    /** Durch kommen Wecker, Medien und Chats, die in Android als "Priorität" markiert sind. */
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun priorityChatsPolicy() = NotificationManager.Policy(
        NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
            NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or
            NotificationManager.Policy.PRIORITY_CATEGORY_CONVERSATIONS,
        NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
        NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
        0,
        NotificationManager.Policy.CONVERSATION_SENDERS_IMPORTANT,
    )

    /**
     * Alles hörbar: "Nicht stören" aus, Klingelmodus normal, stumme Regler auf halbe Stärke.
     * false = "Nicht stören" bleibt an, weil es außerhalb der App eingeschaltet wurde.
     */
    fun makeAudible(): Boolean {
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        listOf(AudioManager.STREAM_RING, AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_MUSIC)
            .filter { audio.getStreamVolume(it) == 0 }
            .forEach { audio.setStreamVolume(it, audio.getStreamMaxVolume(it) / 2, 0) }
        return notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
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
