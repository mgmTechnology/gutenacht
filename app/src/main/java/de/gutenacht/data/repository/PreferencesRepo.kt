package de.gutenacht.data.repository

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.gutenacht.data.model.AppTheme
import de.gutenacht.data.model.MuteMode
import de.gutenacht.data.model.NightPlan
import de.gutenacht.data.model.Settings
import de.gutenacht.data.model.TimerState
import de.gutenacht.data.model.WakeSettings
import de.gutenacht.domain.AudioSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "gutenacht")

class PreferencesRepo(private val context: Context) {

    private object Keys {
        val active = booleanPreferencesKey("is_timer_active")
        val end = longPreferencesKey("end_time_millis")
        val timerMode = stringPreferencesKey("timer_mode")
        val previous = stringPreferencesKey("previous_audio")
        val applied = stringPreferencesKey("applied_audio")
        val planManaged = booleanPreferencesKey("timer_from_plan")
        val mode = stringPreferencesKey("selected_mode")
        val textLarge = booleanPreferencesKey("text_scale_large")
        val muteMedia = booleanPreferencesKey("mute_media")
        val widget = stringPreferencesKey("widget_presets")
        val tile = intPreferencesKey("tile_minutes")
        val notifyOnEnd = booleanPreferencesKey("notify_on_end")
        val planEnabled = booleanPreferencesKey("plan_enabled")
        val planStart = intPreferencesKey("plan_start")
        val planEnd = intPreferencesKey("plan_end")
        val planDays = stringPreferencesKey("plan_days")
        val planMode = stringPreferencesKey("plan_mode")
        val planAlarm = booleanPreferencesKey("plan_end_at_alarm")
        val extend = intPreferencesKey("extend_minutes")
        val until = intPreferencesKey("until_minute")
        val theme = stringPreferencesKey("theme")
        val introSeen = booleanPreferencesKey("intro_seen")
        val priorityChats = booleanPreferencesKey("priority_chats")
        val wakeEnabled = booleanPreferencesKey("wake_enabled")
        val wakeMinute = intPreferencesKey("wake_minute")
        val wakeDays = stringPreferencesKey("wake_days")
        val wakeSnooze = intPreferencesKey("wake_snooze")
        val wakeVibrate = booleanPreferencesKey("wake_vibrate")
        val wakeSound = booleanPreferencesKey("wake_sound")
    }

    val timerState: Flow<TimerState> =
        context.dataStore.data.map(::toTimerState).distinctUntilChanged()

    val settings: Flow<Settings> =
        context.dataStore.data.map(::toSettings).distinctUntilChanged()

    suspend fun currentTimer(): TimerState = timerState.first()

    suspend fun currentSettings(): Settings = settings.first()

    suspend fun saveTimer(state: TimerState) {
        context.dataStore.edit {
            it[Keys.active] = state.isActive
            it[Keys.end] = state.endTimeMillis
            it[Keys.timerMode] = state.mode.name
            it[Keys.previous] = state.previous.encode()
            it[Keys.applied] = state.applied.encode()
            it[Keys.planManaged] = state.planManaged
        }
    }

    suspend fun updateSettings(change: (Settings) -> Settings) {
        context.dataStore.edit { prefs: MutablePreferences ->
            val s = change(toSettings(prefs))
            prefs[Keys.mode] = s.mode.name
            prefs[Keys.textLarge] = s.textLarge
            prefs[Keys.muteMedia] = s.muteMedia
            prefs[Keys.widget] = s.widgetPresets.joinToString(",")
            prefs[Keys.tile] = s.tileMinutes
            prefs[Keys.notifyOnEnd] = s.notifyOnEnd
            prefs[Keys.planEnabled] = s.plan.enabled
            prefs[Keys.planStart] = s.plan.startMinute
            prefs[Keys.planEnd] = s.plan.endMinute
            prefs[Keys.planDays] = s.plan.days.joinToString(",")
            prefs[Keys.planMode] = s.plan.mode.name
            prefs[Keys.planAlarm] = s.plan.endAtAlarm
            prefs[Keys.extend] = s.extendMinutes
            prefs[Keys.until] = s.untilMinute
            prefs[Keys.theme] = s.theme.name
            prefs[Keys.introSeen] = s.introSeen
            prefs[Keys.priorityChats] = s.priorityChats
            prefs[Keys.wakeEnabled] = s.wake.enabled
            prefs[Keys.wakeMinute] = s.wake.minute
            prefs[Keys.wakeDays] = s.wake.days.joinToString(",")
            prefs[Keys.wakeSnooze] = s.wake.snoozeMinutes
            prefs[Keys.wakeVibrate] = s.wake.vibrate
            prefs[Keys.wakeSound] = s.wake.sound
        }
    }

    private fun toTimerState(p: Preferences) = TimerState(
        isActive = p[Keys.active] ?: false,
        endTimeMillis = p[Keys.end] ?: 0L,
        mode = (modeOf(p[Keys.timerMode])).withoutSilent(),
        previous = decodeSnapshot(p[Keys.previous]),
        applied = decodeSnapshot(p[Keys.applied]),
        planManaged = p[Keys.planManaged] ?: false,
    )

    private fun toSettings(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            mode = (modeOf(p[Keys.mode])).withoutSilent(),
            textLarge = p[Keys.textLarge] ?: d.textLarge,
            muteMedia = p[Keys.muteMedia] ?: d.muteMedia,
            widgetPresets = intList(p[Keys.widget], d.widgetPresets),
            tileMinutes = p[Keys.tile] ?: d.tileMinutes,
            notifyOnEnd = p[Keys.notifyOnEnd] ?: d.notifyOnEnd,
            extendMinutes = p[Keys.extend] ?: d.extendMinutes,
            untilMinute = p[Keys.until] ?: d.untilMinute,
            introSeen = p[Keys.introSeen] ?: d.introSeen,
            theme = AppTheme.entries.firstOrNull { it.name == p[Keys.theme] } ?: d.theme,
            priorityChats = p[Keys.priorityChats] ?: d.priorityChats,
            wake = WakeSettings(
                enabled = p[Keys.wakeEnabled] ?: d.wake.enabled,
                minute = p[Keys.wakeMinute] ?: d.wake.minute,
                days = p[Keys.wakeDays]?.split(",")?.mapNotNull(String::toIntOrNull)?.toSet() ?: d.wake.days,
                snoozeMinutes = p[Keys.wakeSnooze] ?: d.wake.snoozeMinutes,
                vibrate = p[Keys.wakeVibrate] ?: d.wake.vibrate,
                sound = p[Keys.wakeSound] ?: d.wake.sound,
            ),
            plan = NightPlan(
                enabled = p[Keys.planEnabled] ?: d.plan.enabled,
                startMinute = p[Keys.planStart] ?: d.plan.startMinute,
                endMinute = p[Keys.planEnd] ?: d.plan.endMinute,
                days = p[Keys.planDays]?.split(",")?.mapNotNull(String::toIntOrNull)?.toSet() ?: d.plan.days,
                mode = (p[Keys.planMode]?.let(::modeOf) ?: d.plan.mode).withoutSilent(),
                endAtAlarm = p[Keys.planAlarm] ?: d.plan.endAtAlarm,
            ),
        )
    }

    private fun modeOf(name: String?) = MuteMode.entries.firstOrNull { it.name == name } ?: MuteMode.SILENT

    private fun intList(raw: String?, default: List<Int>): List<Int> =
        raw?.split(",")?.mapNotNull(String::toIntOrNull)?.takeIf { it.size == default.size } ?: default

    private fun AudioSnapshot.encode() = "$ringerMode,$interruptionFilter,$mediaVolume"

    private fun decodeSnapshot(raw: String?): AudioSnapshot {
        val v = intList(raw, listOf(0, 0, 0))
        return AudioSnapshot(v[0], v[1], v[2])
    }
}

/** "Lautlos" gibt es in der Oberfläche nicht mehr; alte Einstellungen werden zu "Alles still". */
private fun MuteMode.withoutSilent() = if (this == MuteMode.SILENT) MuteMode.DND else this
