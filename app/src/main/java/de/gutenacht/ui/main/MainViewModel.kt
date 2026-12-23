package de.gutenacht.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.gutenacht.container
import de.gutenacht.data.model.Settings
import de.gutenacht.data.model.TimerState
import de.gutenacht.system.TimerController
import de.gutenacht.system.TimerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UiState(
    val timer: TimerState = TimerState(),
    val settings: Settings = Settings(),
    val now: Long = System.currentTimeMillis(),
)

enum class Problem { NONE, NEEDS_POLICY_ACCESS, RESTORE_FAILED, DND_STILL_ON }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.container
    val problem = MutableStateFlow(Problem.NONE)
    /** Kurze Bestätigung nach "Alles wieder normal". */
    val done = MutableStateFlow(false)

    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000)
        }
    }

    val uiState = combine(container.repo.timerState, container.repo.settings, ticker, ::UiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun startFor(minutes: Int) = startUntil(System.currentTimeMillis() + minutes * 60_000L)

    fun startOpenEnded() = startUntil(TimerState.END_OPEN)

    fun startUntil(endMillis: Long) = viewModelScope.launch {
        if (container.timer.start(endMillis)) {
            TimerService.start(getApplication(), TimerService.ACTION_SHOW)
        } else {
            problem.value = Problem.NEEDS_POLICY_ACCESS
        }
    }

    fun stop() = viewModelScope.launch {
        if (!container.timer.stop()) problem.value = Problem.RESTORE_FAILED
        TimerService.start(getApplication(), TimerService.ACTION_SHOW)
    }

    fun makeNormal() = viewModelScope.launch {
        when (container.timer.makeNormal()) {
            TimerController.NormalResult.DONE -> done.value = true
            TimerController.NormalResult.DND_STILL_ON -> problem.value = Problem.DND_STILL_ON
            TimerController.NormalResult.NO_ACCESS -> problem.value = Problem.NEEDS_POLICY_ACCESS
        }
        TimerService.start(getApplication(), TimerService.ACTION_SHOW)
    }

    fun extend() = viewModelScope.launch {
        container.timer.extend(container.repo.currentSettings().extendMinutes)
        TimerService.start(getApplication(), TimerService.ACTION_SHOW)
    }

    /** Beim Öffnen der App: überfälligen oder verwaisten Timer nachziehen. */
    fun reconcile() = viewModelScope.launch {
        container.plan.apply(container.repo.currentSettings().plan)
        container.wake.apply(container.repo.currentSettings().wake)
        if (container.repo.currentTimer().isActive) {
            TimerService.start(getApplication(), TimerService.ACTION_SHOW)
        }
    }

    fun updateSettings(change: (Settings) -> Settings) = viewModelScope.launch {
        val before = container.repo.currentSettings()
        container.repo.updateSettings(change)
        val after = container.repo.currentSettings()
        if (before.plan != after.plan) container.plan.apply(after.plan)
        if (before.wake != after.wake) container.wake.apply(after.wake)
    }
}
