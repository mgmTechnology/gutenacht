package de.gutenacht.system

import android.app.AlarmManager
import android.content.Context

/** Apps, die interne Termine als "Wecker" anmelden. HyperOS-Kalender: täglich 00:00. */
private val NOT_A_WAKE_ALARM = setOf("com.xiaomi.calendar")

/**
 * Nächster Wecker einer Uhr-App. Android liefert nur den frühesten Eintrag; steht davor ein
 * ausgeschlossener, ist der eigentliche Wecker erst danach sichtbar.
 */
fun Context.nextWakeAlarmMillis(): Long? = getSystemService(AlarmManager::class.java).nextAlarmClock
    ?.takeIf { it.showIntent?.creatorPackage !in NOT_A_WAKE_ALARM }
    ?.triggerTime
