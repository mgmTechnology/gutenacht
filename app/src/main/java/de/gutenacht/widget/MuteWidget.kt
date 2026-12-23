package de.gutenacht.widget

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import de.gutenacht.R
import de.gutenacht.container
import de.gutenacht.domain.TimerLogic
import de.gutenacht.system.QuickActionActivity
import java.util.Date

class MuteWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.container.repo
        val initialState = repo.currentTimer()
        val initialSettings = repo.currentSettings()
        provideContent {
            val state = androidx.compose.runtime.produceState(initialState) {
                repo.timerState.collect { value = it }
            }.value
            val settings = androidx.compose.runtime.produceState(initialSettings) {
                repo.settings.collect { value = it }
            }.value
            val white = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, textAlign = TextAlign.Center)

            Column(
                modifier = GlanceModifier.fillMaxSize().background(Color(0xFF0F1E36))
                    .cornerRadius(20.dp).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.isActive) {
                        if (state.isOpenEnded) context.getString(R.string.status_open) else context.getString(
                            R.string.status_until,
                            DateFormat.getTimeFormat(context).format(Date(state.endTimeMillis)),
                        )
                    } else {
                        context.getString(R.string.status_off)
                    },
                    style = white,
                )
                Spacer(GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    val buttons = if (state.isActive) {
                        listOf(context.getString(R.string.action_stop) to 0)
                    } else {
                        settings.widgetPresets.map { TimerLogic.durationLabel(it) to it }
                    }
                    buttons.forEachIndexed { index, (label, minutes) ->
                        if (index > 0) Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier.defaultWeight().height(44.dp)
                                .background(Color(0xFF1C355E)).cornerRadius(22.dp)
                                .clickable(actionStartActivity(QuickActionActivity.intent(context, minutes))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, style = white)
                        }
                    }
                }
            }
        }
    }
}

class MuteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MuteWidget()
}
