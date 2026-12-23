package de.gutenacht.ui.main

import androidx.compose.ui.semantics.Role
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.fillMaxWidth
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.MaterialTheme
import de.gutenacht.ui.components.AppSwitch
import de.gutenacht.ui.components.Hint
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.gutenacht.R
import de.gutenacht.data.model.WakeSettings
import de.gutenacht.system.RingService
import de.gutenacht.ui.components.AppCard
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WakeCard(wake: WakeSettings, onChange: (WakeSettings) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24 = DateFormat.is24HourFormat(context)
    val time = LocalTime.of(wake.minute / 60, wake.minute % 60)
        .format(DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a"))

    AppCard(highlight = wake.enabled) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.wake_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(if (wake.enabled) R.string.state_on else R.string.state_off),
                        fontWeight = FontWeight.Bold,
                        color = if (wake.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton({ picking = true }) {
                    Text(
                        time,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (wake.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    )
                }
                AppSwitch(wake.enabled, { onChange(wake.copy(enabled = it)) })
            }
            Hint(stringResource(R.string.hint_wake))
            if (!wake.enabled) return@Column

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day.value in wake.days,
                        onClick = {
                            val days = if (day.value in wake.days) wake.days - day.value else wake.days + day.value
                            onChange(wake.copy(days = days))
                        },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                    )
                }
            }
            if (wake.days.isEmpty()) Text(stringResource(R.string.wake_once), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.wake_snooze), Modifier.weight(1f))
                listOf(5, 10, 15).forEach { minutes ->
                    FilterChip(
                        selected = wake.snoozeMinutes == minutes,
                        onClick = { onChange(wake.copy(snoozeMinutes = minutes)) },
                        label = { Text("$minutes") },
                    )
                }
            }
            Text(stringResource(R.string.wake_how), style = MaterialTheme.typography.titleSmall)
            listOf(
                Triple(true, true, R.string.wake_sound_vibrate),
                Triple(true, false, R.string.wake_sound_only),
                Triple(false, true, R.string.wake_vibrate_only),
            ).forEach { (sound, vibrate, label) ->
                val selected = wake.sound == sound && (!sound || wake.vibrate == vibrate)
                Row(
                    modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton) {
                        onChange(wake.copy(sound = sound, vibrate = vibrate))
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(stringResource(label))
                }
            }
            if (!wake.sound) Hint(stringResource(R.string.wake_vibrate_warning))
            TextButton({ RingService.ring(context, test = true) }) { Text(stringResource(R.string.wake_test)) }

            // Zwei Dinge, die den Wecker unbemerkt unbrauchbar machen.
            if (context.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) == 0 && wake.sound) {
                Text(stringResource(R.string.wake_volume_zero), color = MaterialTheme.colorScheme.error)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            ) {
                TextButton({
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }) { Text(stringResource(R.string.wake_allow_fullscreen)) }
            }
        }
    }

    if (picking) {
        val state = rememberTimePickerState(wake.minute / 60, wake.minute % 60, is24)
        AlertDialog(
            onDismissRequest = { picking = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton({
                    picking = false
                    onChange(wake.copy(minute = state.hour * 60 + state.minute, enabled = true))
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
