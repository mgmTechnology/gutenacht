package de.gutenacht.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import de.gutenacht.data.model.TimerState

class AlarmScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    fun schedule(atMillis: Long) {
        // Unbefristet: kein Alarm, ein alter wird verworfen.
        if (atMillis == TimerState.END_OPEN) return cancel()
        if (canScheduleExact()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, intent())
        } else {
            // Rückfall (nur Android 12 bei entzogenem Recht): kann sich im Doze verzögern.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, intent())
        }
    }

    fun cancel() = alarms.cancel(intent())

    private fun intent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, UnmuteReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
