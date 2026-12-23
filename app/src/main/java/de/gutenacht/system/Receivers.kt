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

/** Beginn des Nachtplans. Ohne Service-Start wird nur der nächste Termin geplant. */
class PlanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_RECHECK) {
            // Scheitert der Start, bleibt die bisherige Endzeit bestehen.
            TimerService.start(context, TimerService.ACTION_PLAN_RECHECK)
            return
        }
        if (TimerService.start(context, TimerService.ACTION_PLAN_START)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                context.container.plan.apply(context.container.repo.currentSettings().plan)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_RECHECK = "de.gutenacht.PLAN_RECHECK"
    }
}

/** Weckzeit erreicht. */
class WakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!RingService.ring(context, snoozed = intent.getBooleanExtra(EXTRA_SNOOZED, false))) {
            Notifications.showMissedAlarm(context)
        }
    }

    companion object {
        const val EXTRA_SNOOZED = "snoozed"
    }
}

/** Nach Neustart, App-Update oder Zeitumstellung werden die Alarme neu aufgebaut. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val handled = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
        if (intent.action !in handled) return
        if (!TimerService.start(context, TimerService.ACTION_RESTORE)) {
            Log.w("BootReceiver", "Service konnte nicht gestartet werden")
        }
    }
}
