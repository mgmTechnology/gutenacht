package de.gutenacht.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import de.gutenacht.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Alarm abgelaufen. Das Zurücksetzen läuft im Foreground Service, weil Android 17
 * setRingerMode() aus einem reinen Receiver ohne Fehlermeldung verwirft.
 */
class UnmuteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!TimerService.start(context, TimerService.ACTION_EXPIRE)) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    context.container.timer.expire()
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

/** Nach Neustart oder App-Update: Alarme sind verloren und werden neu aufgebaut. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        if (!TimerService.start(context, TimerService.ACTION_RESTORE)) {
            Log.w("BootReceiver", "Service konnte nicht gestartet werden")
        }
    }
}
