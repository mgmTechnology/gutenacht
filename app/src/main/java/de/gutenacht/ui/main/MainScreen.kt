package de.gutenacht.ui.main

import androidx.compose.runtime.mutableIntStateOf
import java.util.Calendar
import de.gutenacht.data.model.WakeSettings
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import android.app.NotificationManager
import android.media.AudioManager
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import de.gutenacht.R
import de.gutenacht.data.model.MuteMode
import de.gutenacht.data.model.Settings
import de.gutenacht.domain.TimerLogic
import de.gutenacht.system.nextWakeAlarmMillis
import de.gutenacht.ui.components.AppCard
import de.gutenacht.ui.components.Hint
import de.gutenacht.ui.settings.NightPlanCard
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

data class MainActions(
    val startFor: (Int) -> Unit,
    val startUntil: (Long) -> Unit,
    val startOpenEnded: () -> Unit,
    val makeNormal: () -> Unit,
    val extend: () -> Unit,
    val updateSettings: ((Settings) -> Settings) -> Unit,
    val openSettings: () -> Unit,
    val requestNotifications: () -> Unit,
)

@Composable
fun MainScreen(state: UiState, actions: MainActions) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TopBar(actions)
        var tab by rememberSaveable { mutableIntStateOf(0) }
        SectionTabs(tab, state.settings.wake) { tab = it }
        if (!state.settings.introSeen) {
            IntroCard { actions.updateSettings { it.copy(introSeen = true) } }
        }
        if (tab == 0) {
            CurrentSound(state.now)
            if (state.timer.isActive) {
                // Während ein Timer läuft, zählen nur Restzeit, Verlängern und Beenden.
                ActiveTimer(state, actions)
            } else {
                TimerCard(state, actions)
                if (!isPhoneNormal(state.now)) {
                    OutlinedButton(onClick = actions.makeNormal, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.action_stop))
                    }
                    Hint(stringResource(R.string.hint_normal))
                }
            }
            NightPlanCard(state.settings.plan) { plan ->
                if (plan.enabled) actions.requestNotifications()
                actions.updateSettings { it.copy(plan = plan) }
            }
        } else {
            WakeCard(state.settings.wake) { wake ->
                if (wake.enabled) actions.requestNotifications()
                actions.updateSettings { it.copy(wake = wake) }
            }
        }
    }
}

/** Kurze Einführung beim ersten Start. */
@Composable
private fun IntroCard(onClose: () -> Unit) {
    AppCard(highlight = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.intro_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.intro_body))
            TextButton(onClick = onClose) { Text(stringResource(R.string.intro_ok)) }
        }
    }
}

/** Tatsächlicher Zustand des Handys. "now" sorgt für die Aktualisierung im Sekundentakt. */
@Composable
private fun CurrentSound(now: Long) {
    val context = LocalContext.current
    val audio = context.getSystemService(AudioManager::class.java)
    val filter = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
    val label = when {
        now <= 0L -> return
        filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN -> R.string.now_dnd
        audio.ringerMode == AudioManager.RINGER_MODE_SILENT -> R.string.now_silent
        audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE -> R.string.now_vibrate
        else -> R.string.now_normal
    }
    Text(
        stringResource(label),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Trennt die zwei unabhängigen Funktionen: Ton-Einstellung und Wecker. */
@Composable
private fun SectionTabs(selected: Int, wake: WakeSettings, onSelect: (Int) -> Unit) {
    val time = DateFormat.getTimeFormat(LocalContext.current).format(
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, wake.minute / 60)
            set(Calendar.MINUTE, wake.minute % 60)
        }.time,
    )
    val wakeLabel = if (wake.enabled) {
        stringResource(R.string.tab_wake_on, time)
    } else {
        stringResource(R.string.tab_wake_off)
    }
    TabRow(selectedTabIndex = selected, containerColor = Color.Transparent) {
        listOf(
            R.drawable.ic_bell_off to stringResource(R.string.tab_quiet),
            R.drawable.ic_clock to wakeLabel,
        ).forEachIndexed { index, (icon, label) ->
            Tab(
                selected = selected == index,
                onClick = { onSelect(index) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                icon = { Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp)) },
                text = { Text(label, style = MaterialTheme.typography.titleSmall) },
            )
        }
    }
}

@Composable
private fun TopBar(actions: MainActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        IconButton(onClick = actions.openSettings) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActiveTimer(state: UiState, actions: MainActions) {
    val context = LocalContext.current
    val until = DateFormat.getTimeFormat(context).format(Date(state.timer.endTimeMillis))
    AppCard {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.timer.isOpenEnded) {
                Text(
                    stringResource(R.string.status_open),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(stringResource(R.string.status_until, until), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    TimerLogic.countdown(state.timer.endTimeMillis - state.now),
                    style = MaterialTheme.typography.displayMedium,
                )
            }
            Button(onClick = actions.makeNormal, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_stop), style = MaterialTheme.typography.titleLarge)
            }
            if (!state.timer.isOpenEnded) {
                OutlinedButton(onClick = actions.extend, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_extend, state.settings.extendMinutes))
                }
            }
        }
    }
}

/** Genau zwei Möglichkeiten: gar nichts oder nur Vibration. */
@Composable
private fun ModeSelector(settings: Settings, onSelect: (MuteMode) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val silentHint = if (settings.priorityChats) R.string.mode_dnd_sub_priority else R.string.mode_dnd_sub
    val items = listOf(
        listOf(MuteMode.DND, R.drawable.ic_dnd, R.string.mode_dnd, silentHint),
        listOf(MuteMode.VIBRATE, R.drawable.ic_vibrate, R.string.mode_vibrate, R.string.mode_vibrate_sub),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (mode, icon, title, sub) ->
            val selected = mode == settings.mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    )
                    .border(
                        if (selected) 2.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape,
                    )
                    .selectable(selected = selected, role = Role.RadioButton) { onSelect(mode as MuteMode) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = selected, onClick = null)
                Icon(painterResource(icon as Int), contentDescription = null, Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title as Int), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(sub as Int), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Hörbar und ohne "Nicht stören"? "now" sorgt für die Aktualisierung. */
@Composable
private fun isPhoneNormal(now: Long): Boolean {
    val context = LocalContext.current
    val filter = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
    return now > 0L &&
        context.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL &&
        (filter == NotificationManager.INTERRUPTION_FILTER_ALL || filter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
}

/** Eine von zwei gleichrangigen Möglichkeiten. */
@Composable
private fun ChoiceRow(selected: Boolean, title: Int, sub: Int, onSelect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(sub))
        }
    }
}

/** Stummschalten: wie, wie lange, starten. Vorher passiert nichts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerCard(state: UiState, actions: MainActions) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var unlimited by rememberSaveable { mutableStateOf(false) }
    // 0 = bis zur Uhrzeit, sonst Dauer in Minuten.
    var duration by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val format = DateFormat.getTimeFormat(context)
    val minute = state.settings.untilMinute
    val time = LocalTime.of(minute / 60, minute % 60)
    val target = TimerLogic.nextOccurrence(
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(state.now), ZoneId.systemDefault()),
        time,
    ).toInstant().toEpochMilli()
    val end = if (duration == 0) target else state.now + duration * 60_000L
    fun setMinute(value: Int) = actions.updateSettings { it.copy(untilMinute = Math.floorMod(value, 24 * 60)) }

    AppCard(highlight = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.timer_title), style = MaterialTheme.typography.titleLarge)

            Text(stringResource(R.string.step_how), style = MaterialTheme.typography.titleMedium)
            ModeSelector(state.settings) { mode -> actions.updateSettings { it.copy(mode = mode) } }

            Text(stringResource(R.string.step_duration), style = MaterialTheme.typography.titleMedium)
            ChoiceRow(!unlimited, R.string.timed, R.string.timed_sub) { unlimited = false }
            ChoiceRow(unlimited, R.string.unlimited, R.string.unlimited_sub) { unlimited = true }
            if (!unlimited) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60, 120, 240).forEach { minutes ->
                        FilterChip(
                            selected = duration == minutes,
                            onClick = { duration = minutes },
                            label = {
                                Text(TimerLogic.durationLabel(minutes), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                FilterChip(
                    selected = duration == 0,
                    onClick = { duration = 0 },
                    label = { Text(stringResource(R.string.until_time)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (duration == 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { setMinute(minute - 15) }) { Text("−15") }
                        TextButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) {
                            Text(format.format(Date(target)), style = MaterialTheme.typography.displayMedium, maxLines = 1)
                        }
                        OutlinedButton(onClick = { setMinute(minute + 15) }) { Text("+15") }
                    }
                    WakeTimeSuggestion(state) { setMinute(it) }
                }
            }

            Text(stringResource(R.string.step_start), style = MaterialTheme.typography.titleMedium)
            Button(
                onClick = {
                    when {
                        unlimited -> actions.startOpenEnded()
                        duration == 0 -> actions.startUntil(target)
                        else -> actions.startFor(duration)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                val mode = stringResource(
                    if (state.settings.mode == MuteMode.VIBRATE) R.string.mode_vibrate else R.string.mode_dnd,
                )
                Text(
                    if (unlimited) {
                        stringResource(R.string.start_button_open, mode)
                    } else {
                        stringResource(R.string.start_button, mode, format.format(Date(end)))
                    },
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showPicker) {
        val picker = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { showPicker = false },
            text = { TimePicker(picker) },
            confirmButton = {
                TextButton(onClick = {
                    showPicker = false
                    setMinute(picker.hour * 60 + picker.minute)
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Übernimmt die Zeit des nächsten Weckers als Ende. Startet noch nichts. */
@Composable
private fun WakeTimeSuggestion(state: UiState, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    val alarm = context.nextWakeAlarmMillis(state.settings.wake) ?: return
    if (alarm - state.now !in 60_000L..86_400_000L) return
    val local = Instant.ofEpochMilli(alarm).atZone(ZoneId.systemDefault()).toLocalTime()
    TextButton(onClick = { onPick(local.hour * 60 + local.minute) }) {
        Text(stringResource(R.string.until_alarm, DateFormat.getTimeFormat(context).format(Date(alarm))))
    }
}
