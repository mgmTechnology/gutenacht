package de.gutenacht.ui

import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import de.gutenacht.R
import de.gutenacht.data.model.AppTheme
import de.gutenacht.system.RingService
import de.gutenacht.ui.theme.GuteNachtTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Date

/** Vollbild beim Klingeln, auch über dem Sperrbildschirm. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            RingService.isRinging.first { !it }
            finish()
        }
        val time = DateFormat.getTimeFormat(this).format(Date())
        setContent {
            GuteNachtTheme(textLarge = false, theme = AppTheme.NIGHT) {
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(time, fontSize = 72.sp, color = Color.White)
                    Text(stringResource(R.string.wake_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
                    OutlinedButton(
                        onClick = { send(RingService.ACTION_SNOOZE) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                    ) { Text(stringResource(R.string.wake_snooze), fontSize = 22.sp) }
                    Button(
                        onClick = { send(RingService.ACTION_DISMISS) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                    ) { Text(stringResource(R.string.wake_off), fontSize = 22.sp) }
                }
            }
        }
    }

    private fun send(action: String) {
        startService(RingService.intent(this, action))
    }
}
