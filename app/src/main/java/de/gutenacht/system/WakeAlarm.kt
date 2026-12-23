package de.gutenacht.system

import android.app.AlarmManager
import android.content.Context
import de.gutenacht.data.model.WakeSettings

/** Apps, die interne Termine als "Wecker" anmelden. HyperOS-Kalender: täglich 00:00. */
private val NOT_A_WAKE_ALARM = setOf("com.xiaomi.calendar")

/**
 * Frühester Wecker: der eigene oder ein fremder. Android liefert für fremde nur den frühesten
 * Eintrag; steht davor ein ausgeschlossener, ist der eigentliche Wecker erst danach sichtbar.
 */
fun Context.nextWakeAlarmMillis(own: WakeSettings): Long? {
    val foreign = getSystemService(AlarmManager::class.java).nextAlarmClock
        ?.takeIf { it.showIntent?.creatorPackage !in NOT_A_WAKE_ALARM }
        ?.triggerTime
    return listOfNotNull(foreign, WakeScheduler.nextMillis(own)).minOrNull()
}
