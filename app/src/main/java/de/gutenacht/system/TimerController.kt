package de.gutenacht.system

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import android.util.Log
import androidx.glance.appwidget.updateAll
import de.gutenacht.data.model.MuteMode
import de.gutenacht.data.model.NightPlan
import de.gutenacht.data.model.TimerState
import de.gutenacht.data.repository.PreferencesRepo
import de.gutenacht.domain.AudioController
import de.gutenacht.domain.TimerLogic
import de.gutenacht.tile.MuteTileService
import de.gutenacht.widget.MuteWidget
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Einzige Stelle, die den Timer-Zustand ändert. Der Mutex verhindert, dass UI,
 * Benachrichtigung und Alarm gleichzeitig schreiben.
 */
class TimerController(
    private val context: Context,
    private val repo: PreferencesRepo,
    private val audio: AudioController,
    private val scheduler: AlarmScheduler,
) {
    private val mutex = Mutex()

    /** Nur aus sichtbarer Activity aufrufen (Android 17: Audio-Härtung). false = Zugriff fehlt. */
    suspend fun start(
        endTimeMillis: Long,
        mode: MuteMode? = null,
        fromPlan: Boolean = false,
    ): Boolean = mutex.withLock {
        if (!audio.hasPolicyAccess()) return@withLock false
        val settings = repo.currentSettings()
        val old = repo.currentTimer()
        try {
            var current = audio.snapshot()
            var baseline = current
            if (old.isActive) {
                baseline = TimerLogic.baseline(current, old.previous, old.applied)
                audio.restore(TimerLogic.restorePlan(current, old.previous, old.applied))
            }
            val selected = mode ?: settings.mode
            audio.apply(selected, settings.muteMedia, settings.priorityChats)
            current = audio.snapshot()
            repo.saveTimer(TimerState(true, endTimeMillis, selected, baseline, current, fromPlan))
        } catch (e: SecurityException) {
            Log.w(TAG, "Stummschalten nicht erlaubt", e)
            return@withLock false
        }
        scheduler.schedule(endTimeMillis)
        refreshSurfaces()
        true
    }

    /** Beginn des Nachtplans. Ein laufender, längerer Timer wird nicht verkürzt. */
    suspend fun startPlanned(): Boolean {
        val plan = repo.currentSettings().plan
        if (!plan.enabled) return true
        val end = plannedEnd(plan)
        val running = repo.currentTimer()
        // Unbefristet ist eine bewusste Entscheidung und bleibt samt Modus unangetastet.
        if (running.isActive && running.isOpenEnded) return true
        val keepRunning = running.isActive && running.endTimeMillis > end
        val target = if (keepRunning) running.endTimeMillis else end
        val started = start(target, plan.mode, fromPlan = !keepRunning)
        if (started && !keepRunning && plan.endAtAlarm) PlanScheduler(context).scheduleRecheck(target)
        return started
    }

    /** Nach Mitternacht ist der echte Wecker sichtbar: Ende des Plan-Timers nachziehen. */
    suspend fun recheckPlanEnd() = mutex.withLock {
        val state = repo.currentTimer()
        val plan = repo.currentSettings().plan
        if (state.isActive && state.planManaged && plan.enabled && plan.endAtAlarm) {
            val end = plannedEnd(plan)
            if (end != state.endTimeMillis) {
                repo.saveTimer(state.copy(endTimeMillis = end))
                scheduler.schedule(end)
                refreshSurfaces()
            }
        }
    }

    private suspend fun plannedEnd(plan: NightPlan): Long {
        val alarm = context.nextWakeAlarmMillis(repo.currentSettings().wake)
            ?.takeIf { plan.endAtAlarm }
            ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
        return TimerLogic.planEnd(
            ZonedDateTime.now(),
            LocalTime.of(plan.endMinute / 60, plan.endMinute % 60),
            alarm,
        ).toInstant().toEpochMilli()
    }

    suspend fun extend(minutes: Int) = mutex.withLock {
        val state = repo.currentTimer()
        if (state.isActive && !state.isOpenEnded) {
            val end = state.endTimeMillis + minutes * 60_000L
            repo.saveTimer(state.copy(endTimeMillis = end, planManaged = false))
            scheduler.schedule(end)
            refreshSurfaces()
        }
    }

    /** Beendet den Timer. false = Ton konnte nicht zurückgesetzt werden. */
    suspend fun stop(): Boolean = mutex.withLock { finish(repo.currentTimer()) }

    enum class NormalResult { DONE, DND_STILL_ON, NO_ACCESS }

    /** Beendet den Timer und schaltet alles laut, unabhängig vom Zustand davor. */
    suspend fun makeNormal(): NormalResult = mutex.withLock {
        if (!audio.hasPolicyAccess()) return@withLock NormalResult.NO_ACCESS
        val state = repo.currentTimer()
        val audible = try {
            audio.makeAudible()
        } catch (e: SecurityException) {
            Log.w(TAG, "Lautschalten nicht erlaubt", e)
            return@withLock NormalResult.NO_ACCESS
        }
        scheduler.cancel()
        if (state.isActive) repo.saveTimer(state.copy(isActive = false))
        refreshSurfaces()
        if (audible) NormalResult.DONE else NormalResult.DND_STILL_ON
    }

    /** Vom Alarm ausgelöst. Kommt er zu früh (z. B. nach Verlängerung), wird neu geplant. */
    suspend fun expire(): Boolean = mutex.withLock {
        val state = repo.currentTimer()
        if (state.isActive && state.endTimeMillis - System.currentTimeMillis() > EARLY_TOLERANCE_MS) {
            scheduler.schedule(state.endTimeMillis)
            true
        } else {
            finish(state)
        }
    }

    private suspend fun finish(state: TimerState): Boolean {
        if (!state.isActive) return true
        var restored = true
        try {
            audio.restore(TimerLogic.restorePlan(audio.snapshot(), state.previous, state.applied))
        } catch (e: SecurityException) {
            Log.w(TAG, "Zurücksetzen nicht erlaubt", e)
            restored = false
        }
        scheduler.cancel()
        if (restored && repo.currentSettings().notifyOnEnd) Notifications.showEnded(context)
        repo.saveTimer(state.copy(isActive = false))
        refreshSurfaces()
        return restored
    }

    private suspend fun refreshSurfaces() {
        MuteWidget().updateAll(context)
        TileService.requestListeningState(context, ComponentName(context, MuteTileService::class.java))
    }

    private companion object {
        const val TAG = "TimerController"
        const val EARLY_TOLERANCE_MS = 2_000L
    }
}
