package de.gutenacht.system

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import de.gutenacht.R
import de.gutenacht.data.model.TimerState
import de.gutenacht.ui.MainActivity
import java.util.Date

object Notifications {
    const val CHANNEL = "timer"
    const val CHANNEL_EVENTS = "events"
    const val CHANNEL_ALARM = "alarm"
    const val ID_TIMER = 1
    const val ID_RING = 4
    private const val ID_ERROR = 2
    private const val ID_ENDED = 3
    private const val ID_MISSED = 5

    /** Countdown zählt das System selbst, keine sekündlichen Updates nötig. */
    fun timer(context: Context, state: TimerState?, extendMinutes: Int = 15): Notification {
        val builder = base(context).setOngoing(true).setContentTitle(context.getString(R.string.notif_title))
        if (state != null) {
            builder.setOnlyAlertOnce(true)
            if (state.isOpenEnded) {
                builder.setContentText(context.getString(R.string.status_open))
            } else {
                val until = DateFormat.getTimeFormat(context).format(Date(state.endTimeMillis))
                builder
                    .setContentText(context.getString(R.string.status_until, until))
                    .setWhen(state.endTimeMillis)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .addAction(0, context.getString(R.string.action_extend, extendMinutes), action(context, TimerService.ACTION_EXTEND, 1))
            }
            builder.addAction(0, context.getString(R.string.action_stop), action(context, TimerService.ACTION_STOP, 2))
        }
        return builder.build()
    }

    fun update(context: Context, state: TimerState, extendMinutes: Int) =
        manager(context).notify(ID_TIMER, timer(context, state, extendMinutes))

    fun showRestoreFailed(context: Context) = manager(context).notify(
        ID_ERROR,
        base(context)
            .setContentTitle(context.getString(R.string.error_restore_title))
            .setContentText(context.getString(R.string.error_restore_text))
            .setAutoCancel(true)
            .build(),
    )

    fun showEnded(context: Context) = manager(context).notify(
        ID_ENDED,
        base(context, CHANNEL_EVENTS)
            .setContentTitle(context.getString(R.string.ended_title))
            .setAutoCancel(true)
            .build(),
    )

    fun showMissedAlarm(context: Context) = manager(context).notify(
        ID_MISSED,
        base(context, CHANNEL_EVENTS)
            .setContentTitle(context.getString(R.string.wake_missed))
            .setAutoCancel(true)
            .build(),
    )

    fun showPlanFailed(context: Context) = manager(context).notify(
        ID_ERROR,
        base(context, CHANNEL_EVENTS)
            .setContentTitle(context.getString(R.string.error_plan_title))
            .setContentText(context.getString(R.string.access_title))
            .setAutoCancel(true)
            .build(),
    )

    private fun base(context: Context, channel: String = CHANNEL) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_bell_off)
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )

    private fun action(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            TimerService.intent(context, action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}
