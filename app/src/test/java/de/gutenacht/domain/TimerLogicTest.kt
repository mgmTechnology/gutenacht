package de.gutenacht.domain

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerLogicTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val normal = AudioSnapshot(ringerMode = 2, interruptionFilter = 1, mediaVolume = 7)
    private val silent = AudioSnapshot(ringerMode = 0, interruptionFilter = 2, mediaVolume = 7)

    private fun at(h: Int, m: Int) = ZonedDateTime.of(2026, 12, 23, h, m, 0, 0, zone)

    @Test fun restoresOnlyValuesChangedByApp() {
        val plan = TimerLogic.restorePlan(silent, normal, silent)
        assertEquals(2, plan.ringerMode)
        assertEquals(1, plan.interruptionFilter)
        assertNull(plan.mediaVolume)
    }

    @Test fun keepsManualChange() {
        val manual = silent.copy(ringerMode = 1)
        assertNull(TimerLogic.restorePlan(manual, normal, silent).ringerMode)
    }

    @Test fun restartKeepsOriginalBaseline() {
        assertEquals(normal, TimerLogic.baseline(silent, normal, silent))
    }

    @Test fun pastTimeMeansTomorrow() {
        val target = TimerLogic.nextOccurrence(at(15, 0), LocalTime.of(14, 30))
        assertEquals(24, target.dayOfMonth)
        assertEquals(14, target.hour)
    }

    @Test fun currentMinuteMeansTomorrow() {
        assertEquals(24, TimerLogic.nextOccurrence(at(15, 0), LocalTime.of(15, 0)).dayOfMonth)
    }

    @Test fun planStartsTodayIfStillAhead() {
        val next = TimerLogic.nextPlanStart(at(15, 0), LocalTime.of(22, 30), setOf(DayOfWeek.WEDNESDAY))
        assertEquals(at(22, 30), next)
    }

    @Test fun planWaitsOneWeekIfTodayIsOver() {
        val next = TimerLogic.nextPlanStart(at(23, 0), LocalTime.of(22, 30), setOf(DayOfWeek.WEDNESDAY))
        assertEquals(30, next?.dayOfMonth)
    }

    @Test fun planWithoutDaysNeverStarts() {
        assertNull(TimerLogic.nextPlanStart(at(15, 0), LocalTime.of(22, 30), emptySet()))
    }

    @Test fun planEndsWithAlarm() {
        val alarm = at(6, 0).plusDays(1)
        assertEquals(alarm, TimerLogic.planEnd(at(22, 30), LocalTime.of(6, 30), alarm))
    }

    @Test fun planIgnoresNapAndLateAlarm() {
        val fixed = at(6, 30).plusDays(1)
        assertEquals(fixed, TimerLogic.planEnd(at(22, 30), LocalTime.of(6, 30), at(23, 0)))
        assertEquals(fixed, TimerLogic.planEnd(at(22, 30), LocalTime.of(6, 30), at(0, 0).plusDays(1)))
        assertEquals(fixed, TimerLogic.planEnd(at(22, 30), LocalTime.of(6, 30), at(12, 0).plusDays(1)))
        assertEquals(fixed, TimerLogic.planEnd(at(22, 30), LocalTime.of(6, 30), null))
    }

    @Test fun planRechecksAfterMidnightOnlyWhileRunning() {
        val end = at(6, 30).plusDays(1)
        assertEquals(at(0, 5).plusDays(1), TimerLogic.planRecheck(at(22, 30), end))
        assertNull(TimerLogic.planRecheck(at(0, 30), at(6, 30)))
    }

    @Test fun wakeWithoutDaysRingsNextMatchingTime() {
        assertEquals(at(6, 30).plusDays(1), TimerLogic.nextWake(at(22, 0), LocalTime.of(6, 30), emptySet()))
    }

    @Test fun wakeSkipsUnselectedDays() {
        val next = TimerLogic.nextWake(at(22, 0), LocalTime.of(6, 30), setOf(DayOfWeek.MONDAY))
        assertEquals(28, next.dayOfMonth)
    }

    @Test fun planRechecksAfterMidnightOnlyWhileRunning() {
        val end = at(6, 30).plusDays(1)
        assertEquals(at(0, 5).plusDays(1), TimerLogic.planRecheck(at(22, 30), end))
        assertNull(TimerLogic.planRecheck(at(0, 30), at(6, 30)))
    }

    @Test fun planRechecksAfterMidnightOnlyWhileRunning() {
        val end = at(6, 30).plusDays(1)
        assertEquals(at(0, 5).plusDays(1), TimerLogic.planRecheck(at(22, 30), end))
        assertNull(TimerLogic.planRecheck(at(0, 30), at(6, 30)))
    }

    @Test fun halfHourSlotsSkipTooClose() {
        val slots = TimerLogic.halfHourSlots(at(10, 55), 3)
        assertEquals(listOf(at(11, 30), at(12, 0), at(12, 30)), slots)
    }

    @Test fun formats() {
        assertEquals("45 min", TimerLogic.durationLabel(45))
        assertEquals("2 h", TimerLogic.durationLabel(120))
        assertEquals("1 h 30", TimerLogic.durationLabel(90))
        assertEquals("15:00", TimerLogic.countdown(900_000))
        assertEquals("1:00:01", TimerLogic.countdown(3_600_001))
        assertEquals("00:00", TimerLogic.countdown(-5))
    }
}
