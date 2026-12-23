package de.gutenacht.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.gutenacht.data.model.WakeSettings
import de.gutenacht.domain.TimerLogic
import de.gutenacht.ui.MainActivity
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/** Plant den eigenen Wecker als AlarmClock (durchbricht Doze, Symbol in der Statusleiste). */
class WakeScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun apply(wake: WakeSettings) {
        val next = nextMillis(wake)
        if (next == null) {
            alarms.cancel(ring(REQUEST_MAIN))
            alarms.cancel(ring(REQUEST_SNOOZE))
        } else {
            set(next, REQUEST_MAIN)
        }
    }

    fun snooze(minutes: Int) = set(System.currentTimeMillis() + minutes * 60_000L, REQUEST_SNOOZE)

    private fun set(atMillis: Long, request: Int) {
        if (!AlarmScheduler(context).canScheduleExact()) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, ring(request))
            return
        }
        val show = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), ring(request))
    }

    private fun ring(request: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        request,
        Intent(context, WakeReceiver::class.java).putExtra(WakeReceiver.EXTRA_SNOOZED, request == REQUEST_SNOOZE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val REQUEST_MAIN = 11
        private const val REQUEST_SNOOZE = 12

        fun nextMillis(wake: WakeSettings): Long? = if (!wake.enabled) {
            null
        } else {
            TimerLogic.nextWake(
                ZonedDateTime.now(),
                LocalTime.of(wake.minute / 60, wake.minute % 60),
                wake.days.map { DayOfWeek.of(it) }.toSet(),
            ).toInstant().toEpochMilli()
        }
    }
}
