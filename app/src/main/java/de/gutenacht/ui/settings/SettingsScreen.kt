package de.gutenacht.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.gutenacht.R
import de.gutenacht.data.model.AppTheme
import de.gutenacht.data.model.Settings
import de.gutenacht.domain.TimerLogic
import de.gutenacht.ui.components.AppCard
import de.gutenacht.ui.components.DurationDialog
import de.gutenacht.ui.components.FaqAccordion
import de.gutenacht.ui.components.Hint
import de.gutenacht.ui.components.SwitchRow
import de.gutenacht.ui.components.SectionTitle
import de.gutenacht.ui.theme.paletteFor

@Composable
fun SettingsScreen(
    settings: Settings,
    onChange: ((Settings) -> Settings) -> Unit,
    onOpenAppSettings: () -> Unit,
    onBack: () -> Unit,
) {
    var editWidget by rememberSaveable { mutableIntStateOf(-1) }
    BackHandler(onBack = onBack)

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)
        }
        Text(stringResource(R.string.group_timer), style = MaterialTheme.typography.titleMedium)
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchRow(
                    stringResource(R.string.setting_priority_chats),
                    stringResource(R.string.hint_priority_chats),
                    settings.priorityChats,
                ) { checked -> onChange { it.copy(priorityChats = checked) } }
                SwitchRow(
                    stringResource(R.string.setting_media),
                    stringResource(R.string.hint_media),
                    settings.muteMedia,
                ) { checked -> onChange { it.copy(muteMedia = checked) } }
                SwitchRow(
                    stringResource(R.string.setting_notify_end),
                    stringResource(R.string.hint_notify_end),
                    settings.notifyOnEnd,
                ) { checked -> onChange { it.copy(notifyOnEnd = checked) } }
                SectionTitle(stringResource(R.string.setting_extend))
                Hint(stringResource(R.string.hint_extend))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 15, 30).forEach { minutes ->
                        FilterChip(
                            selected = settings.extendMinutes == minutes,
                            onClick = { onChange { it.copy(extendMinutes = minutes) } },
                            label = { Text(TimerLogic.durationLabel(minutes)) },
                        )
                    }
                }
            }
        }
        Text(stringResource(R.string.group_night), style = MaterialTheme.typography.titleMedium)
        NightPlanCard(settings.plan) { plan -> onChange { it.copy(plan = plan) } }
        Text(stringResource(R.string.group_quick), style = MaterialTheme.typography.titleMedium)
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(stringResource(R.string.setting_tile))
                Hint(stringResource(R.string.hint_tile))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60).forEach { minutes ->
                        FilterChip(
                            selected = settings.tileMinutes == minutes,
                            onClick = { onChange { it.copy(tileMinutes = minutes) } },
                            label = { Text(TimerLogic.durationLabel(minutes)) },
                        )
                    }
                }
                SectionTitle(stringResource(R.string.setting_widget))
                Hint(stringResource(R.string.hint_widget))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.widgetPresets.forEachIndexed { index, minutes ->
                        FilterChip(
                            selected = false,
                            onClick = { editWidget = index },
                            label = { Text(TimerLogic.durationLabel(minutes)) },
                        )
                    }
                }
            }
        }
        Text(stringResource(R.string.group_look), style = MaterialTheme.typography.titleMedium)
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchRow(
                    stringResource(R.string.setting_large_text),
                    stringResource(R.string.hint_large_text),
                    settings.textLarge,
                ) { checked -> onChange { it.copy(textLarge = checked) } }
                SectionTitle(stringResource(R.string.setting_theme))
                AppTheme.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { theme ->
                            val colors = paletteFor(theme).scheme
                            FilterChip(
                                selected = settings.theme == theme,
                                onClick = { onChange { it.copy(theme = theme) } },
                                leadingIcon = {
                                    Box(
                                        Modifier.size(18.dp)
                                            .background(colors.primary, CircleShape)
                                            .border(3.dp, colors.background, CircleShape),
                                    )
                                },
                                label = { Text(theme.label) },
                            )
                        }
                    }
                }
            }
        }
        Text(stringResource(R.string.group_help), style = MaterialTheme.typography.titleMedium)
        AppCard {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.setting_battery), color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onOpenAppSettings) { Text(stringResource(R.string.open_app_settings)) }
            }
        }
        FaqAccordion(R.drawable.ic_info, stringResource(R.string.faq_what), stringResource(R.string.faq_what_body))
        FaqAccordion(R.drawable.ic_settings, stringResource(R.string.faq_how), stringResource(R.string.faq_how_body))
        FaqAccordion(R.drawable.ic_info, stringResource(R.string.faq_use), stringResource(R.string.faq_use_body))
    }

    if (editWidget >= 0) {
        val slot = editWidget
        DurationDialog(
            initialMinutes = settings.widgetPresets[slot],
            onConfirm = { minutes ->
                editWidget = -1
                onChange { s -> s.copy(widgetPresets = s.widgetPresets.toMutableList().also { it[slot] = minutes }) }
            },
            onDismiss = { editWidget = -1 },
        )
    }
}
