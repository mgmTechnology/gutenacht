package de.gutenacht.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import de.gutenacht.ui.components.AppSwitch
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.gutenacht.R
import de.gutenacht.data.model.MuteMode
import de.gutenacht.data.model.NightPlan
import de.gutenacht.ui.components.AppCard
import de.gutenacht.ui.components.SectionTitle
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun NightPlanCard(plan: NightPlan, onChange: (NightPlan) -> Unit) {
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) } // true = Beginn, false = Ende
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a")
    fun label(minute: Int) = LocalTime.of(minute / 60, minute % 60).format(pattern)

    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.plan_title), Modifier.weight(1f))
                AppSwitch(plan.enabled, { onChange(plan.copy(enabled = it)) })
            }
            if (plan.enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ picking = true }) {
                        Text(stringResource(R.string.plan_from, label(plan.startMinute)))
                    }
                    OutlinedButton({ picking = false }) {
                        Text(stringResource(R.string.plan_to, label(plan.endMinute)))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.plan_end_at_alarm), Modifier.weight(1f))
                    AppSwitch(plan.endAtAlarm, { onChange(plan.copy(endAtAlarm = it)) })
                }
                SectionTitle(stringResource(R.string.plan_days))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day.value in plan.days,
                            onClick = {
                                val days = if (day.value in plan.days) plan.days - day.value else plan.days + day.value
                                onChange(plan.copy(days = days))
                            },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        MuteMode.SILENT to R.string.mode_silent,
                        MuteMode.VIBRATE to R.string.mode_vibrate,
                        MuteMode.DND to R.string.mode_dnd,
                    ).forEach { (mode, name) ->
                        FilterChip(
                            selected = plan.mode == mode,
                            onClick = { onChange(plan.copy(mode = mode)) },
                            label = { Text(stringResource(name)) },
                        )
                    }
                }
            }
        }
    }

    picking?.let { isStart ->
        PlanTimeDialog(
            minute = if (isStart) plan.startMinute else plan.endMinute,
            onConfirm = {
                picking = null
                onChange(if (isStart) plan.copy(startMinute = it) else plan.copy(endMinute = it))
            },
            onDismiss = { picking = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanTimeDialog(minute: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(minute / 60, minute % 60, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton({ onConfirm(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
