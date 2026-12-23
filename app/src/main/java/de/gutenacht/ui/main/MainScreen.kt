package de.gutenacht.ui.main

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import de.gutenacht.ui.theme.CardBlue
import de.gutenacht.ui.theme.CardBorder
import de.gutenacht.ui.theme.PillBorder
import de.gutenacht.R
import de.gutenacht.data.model.MuteMode
import de.gutenacht.data.model.Settings
import de.gutenacht.domain.TimerLogic
import de.gutenacht.system.nextWakeAlarmMillis
import de.gutenacht.ui.components.AppCard
import de.gutenacht.ui.components.DurationDialog
import de.gutenacht.ui.components.FaqAccordion
import de.gutenacht.ui.components.PillButton
import de.gutenacht.ui.theme.Cyan
import de.gutenacht.ui.theme.Secondary
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

/** Drei Seiten mit festen Schnellwahlen ("Auto"). Seite 1 entspricht der Vorlage. */
private val autoPages = listOf(
    listOf(15, 30, 45, 60, 120, 180, 240, 300, 360),
    listOf(5, 10, 20, 25, 40, 50, 75, 90, 150),
    listOf(420, 480, 540, 600, 660, 720, 840, 960, 1440),
)

data class MainActions(
    val startFor: (Int) -> Unit,
    val startUntil: (Long) -> Unit,
    val stop: () -> Unit,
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
        StatusArea(state, actions)
        ModeSelector(state.settings.mode) { mode -> actions.updateSettings { it.copy(mode = mode) } }
        TimerCard(state, actions)
        WakeCard(state.settings.wake) { wake ->
            if (wake.enabled) actions.requestNotifications()
            actions.updateSettings { it.copy(wake = wake) }
        }
        FaqAccordion(R.drawable.ic_info, stringResource(R.string.faq_what), stringResource(R.string.faq_what_body))
        FaqAccordion(R.drawable.ic_settings, stringResource(R.string.faq_how), stringResource(R.string.faq_how_body))
        FaqAccordion(R.drawable.ic_info, stringResource(R.string.faq_use), stringResource(R.string.faq_use_body))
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
        TextButton(onClick = { actions.updateSettings { it.copy(textLarge = !it.textLarge) } }) {
            Text("AA", style = MaterialTheme.typography.titleMedium, color = Secondary)
        }
        IconButton(onClick = actions.openSettings) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings), tint = Secondary)
        }
    }
}

@Composable
private fun StatusArea(state: UiState, actions: MainActions) {
    if (!state.timer.isActive) {
        Text(
            stringResource(R.string.status_off),
            style = MaterialTheme.typography.headlineSmall,
            color = Cyan,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        return
    }
    val context = LocalContext.current
    val until = DateFormat.getTimeFormat(context).format(Date(state.timer.endTimeMillis))
    AppCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                TimerLogic.countdown(state.timer.endTimeMillis - state.now),
                style = MaterialTheme.typography.displayMedium,
                color = Cyan,
            )
            Text(stringResource(R.string.status_until, until), color = Secondary)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = actions.extend) { Text(stringResource(R.string.action_extend, state.settings.extendMinutes)) }
                Button(onClick = actions.stop) { Text(stringResource(R.string.action_stop)) }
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
                    .background(if (mode == selected) MaterialTheme.colorScheme.secondaryContainer else CardBlue)
                    .border(1.dp, if (mode == selected) Cyan else CardBorder, shape)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerCard(state: UiState, actions: MainActions) {
    var untilMode by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var showDuration by rememberSaveable { mutableStateOf(false) }
    var editSlot by rememberSaveable { mutableIntStateOf(-1) }

    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (untilMode) R.string.mute_until else R.string.mute_for),
                    style = MaterialTheme.typography.titleLarge,
                    color = Cyan,
                    modifier = Modifier.weight(1f),
                )
                SingleChoiceSegmentedButtonRow(Modifier.width(132.dp)) {
                    listOf(
                        Triple(true, R.drawable.ic_clock, R.string.tab_time),
                        Triple(false, R.drawable.ic_hourglass, R.string.tab_duration),
                    ).forEachIndexed { index, (value, icon, label) ->
                        SegmentedButton(
                            selected = untilMode == value,
                            onClick = { untilMode = value },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                            icon = {},
                        ) { Icon(painterResource(icon), stringResource(label), Modifier.size(20.dp)) }
                    }
                }
            }

            NextAlarmButton(state, actions.startUntil)
            if (untilMode) {
                UntilGrid(state.now, actions.startUntil)
                TextButton(onClick = { showPicker = true }) { Text(stringResource(R.string.other_time)) }
            } else {
                DurationSection(
                    state = state,
                    actions = actions,
                    onEditSlot = { editSlot = it },
                    onOneOff = { showDuration = true },
                )
            }
        }
    }

    if (showDuration) {
        DurationDialog(
            initialMinutes = 90,
            onConfirm = { showDuration = false; actions.startFor(it) },
            onDismiss = { showDuration = false },
        )
    }
    if (editSlot >= 0) {
        val slot = editSlot
        DurationDialog(
            initialMinutes = state.settings.customPresets[slot],
            onConfirm = { minutes ->
                editSlot = -1
                actions.updateSettings { s ->
                    s.copy(customPresets = s.customPresets.toMutableList().also { it[slot] = minutes })
                }
            },
            onDismiss = { editSlot = -1 },
        )
    }
    if (showPicker) {
        val context = LocalContext.current
        val initial = LocalTime.now().plusHours(1)
        val picker = rememberTimePickerState(initial.hour, 0, DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { showPicker = false },
            text = { TimePicker(picker) },
            confirmButton = {
                TextButton(onClick = {
                    showPicker = false
                    val target = TimerLogic.nextOccurrence(
                        ZonedDateTime.now(),
                        LocalTime.of(picker.hour, picker.minute),
                    )
                    actions.startUntil(target.toInstant().toEpochMilli())
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Nutzt den nächsten Wecker des Systems, sofern er innerhalb von 24 Stunden liegt. */
@Composable
private fun NextAlarmButton(state: UiState, onPick: (Long) -> Unit) {
    val now = state.now
    val context = LocalContext.current
    val alarm = context.nextWakeAlarmMillis(state.settings.wake) ?: return
    if (alarm - now !in 60_000L..86_400_000L) return
    OutlinedButton(
        onClick = { onPick(alarm) },
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, PillBorder),
    ) {
        Text(stringResource(R.string.until_alarm, DateFormat.getTimeFormat(context).format(Date(alarm))))
    }
}

@Composable
private fun DurationSection(
    state: UiState,
    actions: MainActions,
    onEditSlot: (Int) -> Unit,
    onOneOff: () -> Unit,
) {
    val context = LocalContext.current
    val format = DateFormat.getTimeFormat(context)
    val custom = state.settings.useCustom
    val resources = LocalResources.current
    fun endHint(minutes: Int) =
        resources.getString(R.string.until_short, format.format(Date(state.now + minutes * 60_000L)))

    val pager = rememberPagerState { autoPages.size }
    if (custom) {
        PresetGrid(state.settings.customPresets.size) { index, modifier ->
            val minutes = state.settings.customPresets[index]
            PillButton(
                label = TimerLogic.durationLabel(minutes),
                hint = endHint(minutes),
                onClick = { actions.startFor(minutes) },
                onLongClick = { onEditSlot(index) },
                modifier = modifier,
            )
        }
        Text(stringResource(R.string.custom_hint), style = MaterialTheme.typography.labelSmall, color = Secondary)
    } else {
        HorizontalPager(state = pager, pageSpacing = 16.dp) { page ->
            PresetGrid(autoPages[page].size) { index, modifier ->
                val minutes = autoPages[page][index]
                PillButton(
                    label = TimerLogic.durationLabel(minutes),
                    hint = endHint(minutes),
                    onClick = { actions.startFor(minutes) },
                    modifier = modifier,
                )
            }
        }
    }

    if (!custom) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(autoPages.size) { page ->
                Box(
                    Modifier.padding(3.dp)
                        .size(width = if (page == pager.currentPage) 20.dp else 8.dp, height = 8.dp)
                        .background(if (page == pager.currentPage) Cyan else Secondary, CircleShape),
                )
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        listOf(false to R.string.preset_auto, true to R.string.preset_custom).forEach { (value, label) ->
            Text(
                stringResource(label),
                color = if (custom == value) Cyan else Secondary,
                fontWeight = if (custom == value) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .clickable { actions.updateSettings { it.copy(useCustom = value) } }
                    .padding(end = 16.dp, top = 8.dp, bottom = 8.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onOneOff) { Text(stringResource(R.string.one_off)) }
    }
}

@Composable
private fun UntilGrid(now: Long, onPick: (Long) -> Unit) {
    val context = LocalContext.current
    val format = DateFormat.getTimeFormat(context)
    val slots = TimerLogic.halfHourSlots(
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()),
        9,
    )
    PresetGrid(slots.size) { index, modifier ->
        val millis = slots[index].toInstant().toEpochMilli()
        PillButton(
            label = format.format(Date(millis)),
            hint = TimerLogic.durationLabel(((millis - now) / 60_000L).toInt()),
            onClick = { onPick(millis) },
            modifier = modifier,
        )
    }
}

@Composable
private fun PresetGrid(count: Int, item: @Composable (Int, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (0 until count).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { item(it, Modifier.weight(1f)) }
            }
        }
    }
}
