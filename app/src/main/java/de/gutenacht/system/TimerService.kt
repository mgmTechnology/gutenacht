package de.gutenacht.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import de.gutenacht.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Läuft genau so lange wie der Timer und hält die Benachrichtigung. */
class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Muss sofort passieren, sonst beendet das System die App.
        ServiceCompat.startForeground(
            this,
            Notifications.ID_TIMER,
            Notifications.timer(this, null),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
        scope.launch {
            val timer = container.timer
            val restored = when (intent?.action) {
                ACTION_EXPIRE -> timer.expire()
                ACTION_STOP -> timer.stop()
                ACTION_EXTEND -> {
                    timer.extend(container.repo.currentSettings().extendMinutes)
                    true
                }
                ACTION_PLAN_START -> {
                    if (!timer.startPlanned()) Notifications.showPlanFailed(this@TimerService)
                    container.plan.apply(container.repo.currentSettings().plan)
                    true
                }
                ACTION_PLAN_RECHECK -> {
                    timer.recheckPlanEnd()
                    true
                }
                // ACTION_SHOW, ACTION_RESTORE und Neustart durch das System (intent == null)
                else -> {
                    container.plan.apply(container.repo.currentSettings().plan)
                    container.wake.apply(container.repo.currentSettings().wake)
                    val state = container.repo.currentTimer()
                    if (state.isActive && state.endTimeMillis <= System.currentTimeMillis()) {
                        timer.expire()
                    } else {
                        if (state.isActive) container.scheduler.schedule(state.endTimeMillis)
                        if (state.isActive && state.planManaged) {
                            container.plan.scheduleRecheck(state.endTimeMillis)
                        }
                        true
                    }
                }
            }
            if (!restored) Notifications.showRestoreFailed(this@TimerService)

            val state = container.repo.currentTimer()
            if (state.isActive) {
                val step = container.repo.currentSettings().extendMinutes
                Notifications.update(this@TimerService, state, step)
            } else {
                ServiceCompat.stopForeground(this@TimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "show"
        const val ACTION_EXPIRE = "expire"
        const val ACTION_STOP = "stop"
        const val ACTION_EXTEND = "extend"
        const val ACTION_RESTORE = "restore"
        const val ACTION_PLAN_START = "plan_start"
        const val ACTION_PLAN_RECHECK = "plan_recheck"

        fun intent(context: Context, action: String): Intent =
            Intent(context, TimerService::class.java).setAction(action)

        /** false, wenn Android den Start aus dem Hintergrund ablehnt. */
        fun start(context: Context, action: String): Boolean = try {
            ContextCompat.startForegroundService(context, intent(context, action))
            true
        } catch (e: IllegalStateException) {
            Log.w("TimerService", "Start abgelehnt", e)
            false
        }
    }
}
