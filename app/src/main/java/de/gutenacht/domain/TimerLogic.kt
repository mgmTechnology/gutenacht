package de.gutenacht.domain

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Momentaufnahme der Ton-Einstellungen. Reines Kotlin, damit ohne Gerät testbar. */
data class AudioSnapshot(val ringerMode: Int, val interruptionFilter: Int, val mediaVolume: Int)

/** Zu schreibende Werte; null bedeutet "nicht anfassen". */
data class AudioChange(val ringerMode: Int?, val interruptionFilter: Int?, val mediaVolume: Int?)

object TimerLogic {

    /**
     * Ein Wert gehört der App nur, wenn sie ihn geändert hat (applied != previous)
     * und er seitdem unverändert ist (current == applied). Manuelle Änderungen bleiben.
     */
    private fun ownedByApp(current: Int, previous: Int, applied: Int) =
        applied != previous && current == applied

    /** Was beim Ende des Timers zurückgesetzt wird. */
    fun restorePlan(current: AudioSnapshot, previous: AudioSnapshot, applied: AudioSnapshot): AudioChange {
        fun pick(c: Int, p: Int, a: Int): Int? = if (ownedByApp(c, p, a)) p else null
        return AudioChange(
            pick(current.ringerMode, previous.ringerMode, applied.ringerMode),
            pick(current.interruptionFilter, previous.interruptionFilter, applied.interruptionFilter),
            pick(current.mediaVolume, previous.mediaVolume, applied.mediaVolume),
        )
    }

    /** Ausgangszustand, wenn ein laufender Timer neu gestartet wird. */
    fun baseline(current: AudioSnapshot, previous: AudioSnapshot, applied: AudioSnapshot): AudioSnapshot {
        val plan = restorePlan(current, previous, applied)
        return AudioSnapshot(
            plan.ringerMode ?: current.ringerMode,
            plan.interruptionFilter ?: current.interruptionFilter,
            plan.mediaVolume ?: current.mediaVolume,
        )
    }

    /** Nächstes Auftreten der Uhrzeit; liegt sie nicht in der Zukunft, gilt der Folgetag. */
    fun nextOccurrence(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
        val today = now.toLocalDate().atTime(time).atZone(now.zone)
        return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    }

    /** Nächster Beginn des Nachtplans an einem der gewählten Wochentage; null ohne Tage. */
    fun nextPlanStart(now: ZonedDateTime, start: LocalTime, days: Set<DayOfWeek>): ZonedDateTime? =
        (0L..7L).asSequence()
            .map { now.toLocalDate().plusDays(it) }
            .filter { it.dayOfWeek in days }
            .map { it.atTime(start).atZone(now.zone) }
            .firstOrNull { it.isAfter(now) }

    /**
     * Ende des Nachtplans. Ein Wecker ersetzt die feste Zeit nur, wenn er höchstens drei Stunden
     * davor oder danach klingelt (und frühestens in einer Stunde). Andere Alarme zählen nicht.
     */
    fun planEnd(now: ZonedDateTime, end: LocalTime, alarm: ZonedDateTime?): ZonedDateTime {
        val fixed = nextOccurrence(now, end)
        val usable = alarm != null &&
            !alarm.isBefore(now.plusHours(1)) &&
            !alarm.isBefore(fixed.minusHours(3)) &&
            !alarm.isAfter(fixed.plusHours(3))
        return if (usable) alarm else fixed
    }

    /** Zweite Wecker-Prüfung um 00:05, sofern der Timer dann noch läuft. */
    fun planRecheck(now: ZonedDateTime, end: ZonedDateTime): ZonedDateTime? =
        nextOccurrence(now, LocalTime.of(0, 5)).takeIf { it.isBefore(end) }

    /** Nächstes Klingeln; ohne Wochentage einmalig zur nächsten passenden Uhrzeit. */
    fun nextWake(now: ZonedDateTime, time: LocalTime, days: Set<DayOfWeek>): ZonedDateTime =
        nextPlanStart(now, time, days) ?: nextOccurrence(now, time)

    /** Zweite Wecker-Prüfung um 00:05, sofern der Timer dann noch läuft. */
    fun planRecheck(now: ZonedDateTime, end: ZonedDateTime): ZonedDateTime? =
        nextOccurrence(now, LocalTime.of(0, 5)).takeIf { it.isBefore(end) }

    /** Zweite Wecker-Prüfung um 00:05, sofern der Timer dann noch läuft. */
    fun planRecheck(now: ZonedDateTime, end: ZonedDateTime): ZonedDateTime? =
        nextOccurrence(now, LocalTime.of(0, 5)).takeIf { it.isBefore(end) }

    /** Die nächsten halben Stunden, mindestens 10 Minuten in der Zukunft. */
    fun halfHourSlots(now: ZonedDateTime, count: Int): List<ZonedDateTime> {
        var slot = now.truncatedTo(ChronoUnit.HOURS)
        while (slot.isBefore(now.plusMinutes(10))) slot = slot.plusMinutes(30)
        return List(count) { slot.plusMinutes(30L * it) }
    }

    fun durationLabel(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60}"
    }

    /** Restzeit als H:MM:SS bzw. MM:SS, auf volle Sekunden aufgerundet. */
    fun countdown(remainingMillis: Long): String {
        val total = (remainingMillis.coerceAtLeast(0) + 999) / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        fun two(v: Long) = v.toString().padStart(2, '0')
        return if (h > 0) "$h:${two(m)}:${two(s)}" else "${two(m)}:${two(s)}"
    }
}
