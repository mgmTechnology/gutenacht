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
)

data class Settings(
    val mode: MuteMode = MuteMode.SILENT,
    val textLarge: Boolean = false,
    val muteMedia: Boolean = false,
    val useCustom: Boolean = false,
    val customPresets: List<Int> = listOf(5, 10, 20, 25, 50, 75, 90, 150, 480),
    val widgetPresets: List<Int> = listOf(30, 60, 120),
    val tileMinutes: Int = 30,
)
