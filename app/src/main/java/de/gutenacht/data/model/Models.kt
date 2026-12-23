package de.gutenacht.data.model

import de.gutenacht.domain.AudioSnapshot

enum class MuteMode { SILENT, VIBRATE, DND }

data class TimerState(
    val isActive: Boolean = false,
    val endTimeMillis: Long = 0L,
    val mode: MuteMode = MuteMode.SILENT,
    /** Zustand vor dem Start. */
    val previous: AudioSnapshot = AudioSnapshot(0, 0, 0),
    /** Zustand direkt nach dem Anwenden, zum Erkennen manueller Änderungen. */
    val applied: AudioSnapshot = AudioSnapshot(0, 0, 0),
    /** Endzeit stammt vom Nachtplan und darf von ihm angepasst werden. */
    val planManaged: Boolean = false,
) {
    /** Unbefristet: läuft, bis der Nutzer (oder der eigene Wecker) beendet. */
    val isOpenEnded: Boolean get() = endTimeMillis == END_OPEN

    companion object {
        const val END_OPEN = Long.MAX_VALUE
    }
}

/** Automatischer Nachtplan. Zeiten in Minuten ab Mitternacht, Tage 1 = Montag (Tag des Beginns). */
data class NightPlan(
    val enabled: Boolean = false,
    val startMinute: Int = 22 * 60 + 30,
    val endMinute: Int = 6 * 60 + 30,
    val days: Set<Int> = (1..7).toSet(),
    val mode: MuteMode = MuteMode.DND,
    val endAtAlarm: Boolean = false,
)

/** Eigener Wecker. Ohne Wochentage klingelt er einmalig. */
data class WakeSettings(
    val enabled: Boolean = false,
    val minute: Int = 6 * 60 + 30,
    val days: Set<Int> = (1..5).toSet(),
    val snoozeMinutes: Int = 10,
    val vibrate: Boolean = true,
    /** false = Wecker nur mit Vibration. */
    val sound: Boolean = true,
)

enum class AppTheme(val label: String) {
    NIGHT("Nacht"),
    MIDNIGHT("Midnight"),
    IVORY("Ivory"),
    BRITISH_RACING("British Racing"),
    STEEL_ICE("Steel & Ice"),
    CRIMSON_HERITAGE("Crimson Heritage"),
    ARCTIC_BLUE("Arctic Blue"),
}

data class Settings(
    val mode: MuteMode = MuteMode.DND,
    val textLarge: Boolean = false,
    val introSeen: Boolean = false,
    val theme: AppTheme = AppTheme.NIGHT,
    val muteMedia: Boolean = false,
    /** Bei "Nicht stören" in Android priorisierte Chats durchlassen (ab Android 15). */
    val priorityChats: Boolean = true,
    /** Zuletzt gewählte Uhrzeit für "Stumm bis", Minuten ab Mitternacht. */
    val untilMinute: Int = 6 * 60 + 30,
    val widgetPresets: List<Int> = listOf(30, 60, 120),
    val tileMinutes: Int = 30,
    val notifyOnEnd: Boolean = false,
    val extendMinutes: Int = 15,
    val plan: NightPlan = NightPlan(),
    val wake: WakeSettings = WakeSettings(),
)
