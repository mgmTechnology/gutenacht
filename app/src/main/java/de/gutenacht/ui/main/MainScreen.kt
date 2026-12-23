package de.gutenacht.ui.main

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
import de.gutenacht.ui.components.PillButton
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

data class MainActions(
    val startFor: (Int) -> Unit,
    val startUntil: (Long) -> Unit,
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
        CurrentSound(state.now)
        if (!state.settings.introSeen) {
            IntroCard { actions.updateSettings { it.copy(introSeen = true) } }
        }
        if (state.timer.isActive) {
            // Während ein Timer läuft, zählen nur Restzeit, Verlängern und Beenden.
            ActiveTimer(state, actions)
        } else {
            Text(stringResource(R.string.next_timer_mode), style = MaterialTheme.typography.titleSmall)
            ModeSelector(state.settings.mode) { mode -> actions.updateSettings { it.copy(mode = mode) } }
            Hint(
                stringResource(
                    when (state.settings.mode) {
                        MuteMode.SILENT -> R.string.hint_silent
                        MuteMode.VIBRATE -> R.string.hint_vibrate
                        MuteMode.DND -> if (state.settings.priorityChats) R.string.hint_dnd_priority else R.string.hint_dnd
                    },
                ),
            )
            OutlinedButton(onClick = actions.makeNormal, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_stop), style = MaterialTheme.typography.titleMedium)
            }
            Hint(stringResource(R.string.hint_normal))
            TimerCard(state, actions)
        }
        WakeCard(state.settings.wake) { wake ->
            if (wake.enabled) actions.requestNotifications()
            actions.updateSettings { it.copy(wake = wake) }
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
            Text(stringResource(R.string.status_until, until), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                TimerLogic.countdown(state.timer.endTimeMillis - state.now),
                style = MaterialTheme.typography.displayMedium,
            )
            Button(onClick = actions.makeNormal, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.action_stop), style = MaterialTheme.typography.titleLarge)
            }
            OutlinedButton(onClick = actions.extend, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_extend, state.settings.extendMinutes))
            }
        }
    }
}

/** Alle drei Modi sichtbar. Symbol über dem Text, damit auch große Schrift passt. */
@Composable
private fun ModeSelector(selected: MuteMode, onSelect: (MuteMode) -> Unit) {
    val items = listOf(
        Triple(MuteMode.SILENT, R.drawable.ic_bell_off, R.string.mode_silent),
        Triple(MuteMode.VIBRATE, R.drawable.ic_vibrate, R.string.mode_vibrate),
        Triple(MuteMode.DND, R.drawable.ic_dnd, R.string.mode_dnd),
    )
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { (mode, icon, label) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (mode == selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (mode == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                    .selectable(selected = mode == selected, role = Role.RadioButton) { onSelect(mode) }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp))
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

/** Eine Uhrzeit, ein Knopf. Darunter vier feste Dauern. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerCard(state: UiState, actions: MainActions) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val format = DateFormat.getTimeFormat(context)
    val minute = state.settings.untilMinute
    val time = LocalTime.of(minute / 60, minute % 60)
    val target = TimerLogic.nextOccurrence(
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(state.now), ZoneId.systemDefault()),
        time,
    ).toInstant().toEpochMilli()
    val label = format.format(Date(target))
    fun setMinute(value: Int) = actions.updateSettings { it.copy(untilMinute = Math.floorMod(value, 24 * 60)) }

    AppCard {
        Column(
            Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Hint(stringResource(R.string.hint_until))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { setMinute(minute - 15) }) { Text("−15") }
                TextButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.displayMedium, maxLines = 1)
                }
                OutlinedButton(onClick = { setMinute(minute + 15) }) { Text("+15") }
            }
            Button(
                onClick = { actions.startUntil(target) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.status_until, label), style = MaterialTheme.typography.titleLarge)
            }
            NextAlarmButton(state, actions.startUntil)
            Text(stringResource(R.string.or_for), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 120, 240).forEach { minutes ->
                    PillButton(
                        label = TimerLogic.durationLabel(minutes),
                        hint = null,
                        onClick = { actions.startFor(minutes) },
                        modifier = Modifier.weight(1f),
                    )
                }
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

/** Nutzt den nächsten Wecker, sofern er innerhalb von 24 Stunden liegt. */
@Composable
private fun NextAlarmButton(state: UiState, onPick: (Long) -> Unit) {
    val now = state.now
    val context = LocalContext.current
    val alarm = context.nextWakeAlarmMillis(state.settings.wake) ?: return
    if (alarm - now !in 60_000L..86_400_000L) return
    OutlinedButton(
        onClick = { onPick(alarm) },
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(stringResource(R.string.until_alarm, DateFormat.getTimeFormat(context).format(Date(alarm))))
    }
}
