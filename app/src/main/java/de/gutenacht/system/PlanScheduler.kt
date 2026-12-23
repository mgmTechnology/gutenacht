package de.gutenacht.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.gutenacht.data.model.NightPlan
import de.gutenacht.domain.TimerLogic
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Es ist immer höchstens der nächste Beginn geplant. */
class PlanScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun apply(plan: NightPlan) {
        val next = if (plan.enabled) {
            TimerLogic.nextPlanStart(
                ZonedDateTime.now(),
                LocalTime.of(plan.startMinute / 60, plan.startMinute % 60),
                plan.days.map { DayOfWeek.of(it) }.toSet(),
            )
        } else {
            null
        }
        if (next == null) {
            alarms.cancel(intent())
            return
        }
        val at = next.toInstant().toEpochMilli()
        if (AlarmScheduler(context).canScheduleExact()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent())
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent())
        }
    }

    fun scheduleRecheck(endMillis: Long) {
        val end = Instant.ofEpochMilli(endMillis).atZone(ZoneId.systemDefault())
        val at = TimerLogic.planRecheck(ZonedDateTime.now(), end)?.toInstant()?.toEpochMilli() ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            2,
            Intent(context, PlanReceiver::class.java).setAction(PlanReceiver.ACTION_RECHECK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (AlarmScheduler(context).canScheduleExact()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun intent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        1,
        Intent(context, PlanReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
