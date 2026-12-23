package de.gutenacht.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import de.gutenacht.R
import de.gutenacht.container
import de.gutenacht.ui.MainActivity
import kotlinx.coroutines.launch

/**
 * Unsichtbare Activity für Kachel und Widget. Nötig, weil Audio-Änderungen
 * (Android 17) eine sichtbare Activity oder einen Foreground Service verlangen.
 */
class QuickActionActivity : ComponentActivity() {
    private var handled = false

    override fun onResume() {
        super.onResume()
        if (handled) return
        handled = true
        val minutes = intent.getIntExtra(EXTRA_MINUTES, 0)
        lifecycleScope.launch {
            val timer = container.timer
            if (minutes > 0) {
                if (timer.start(System.currentTimeMillis() + minutes * 60_000L)) {
                    TimerService.start(this@QuickActionActivity, TimerService.ACTION_SHOW)
                } else {
                    // Zugriff fehlt: die App führt durch die Freigabe.
                    startActivity(Intent(this@QuickActionActivity, MainActivity::class.java))
                }
            } else {
                if (!timer.stop()) {
                    Toast.makeText(this@QuickActionActivity, R.string.error_restore_title, Toast.LENGTH_LONG).show()
                }
                TimerService.start(this@QuickActionActivity, TimerService.ACTION_SHOW)
            }
            finish()
        }
    }

    companion object {
        private const val EXTRA_MINUTES = "minutes"

        /** minutes = 0 beendet den Timer. Die URI macht die PendingIntents unterscheidbar. */
        fun intent(context: Context, minutes: Int): Intent =
            Intent(context, QuickActionActivity::class.java)
                .setData(Uri.parse("gutenacht://quick/$minutes"))
                .putExtra(EXTRA_MINUTES, minutes)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
