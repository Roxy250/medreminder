package com.yourname.medreminder.reminder

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DoseScheduleTest {
    private val zone = ZoneId.of("UTC")
    private val day = LocalDate.of(2026, 3, 10).toEpochDay()

    private fun start(epochDay: Long) = LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun threeDosesADay() {
        val schedule = Schedule(day, null, listOf(8 * 60, 12 * 60, 20 * 60))
        val doses = schedule.occurrences(start(day) - 1, start(day + 1) - 1, zone)
        assertEquals(listOf(480, 720, 1200), doses.map { it.minuteOfDay })
        assertEquals(listOf(day, day, day), doses.map { it.date })
    }

    @Test
    fun nothingBeforeStartOrAfterEnd() {
        val schedule = Schedule(day, day, listOf(8 * 60))
        assertEquals(0, schedule.occurrences(start(day - 3), start(day) - 1, zone).size)
        assertEquals(0, schedule.occurrences(start(day + 1) - 1, start(day + 5), zone).size)
        assertEquals(1, schedule.occurrences(start(day) - 1, start(day + 5), zone).size)
    }

    @Test
    fun nextDoseAfterNowSkipsEarlierOnes() {
        val schedule = Schedule(day, null, listOf(8 * 60, 20 * 60))
        val afterMorning = start(day) + 9 * 60 * 60_000L
        assertEquals(start(day) + 20 * 60 * 60_000L, schedule.nextAfter(afterMorning, zone))
    }

    @Test
    fun courseThatEndedHasNoNextDose() {
        val schedule = Schedule(day - 10, day - 5, listOf(8 * 60))
        assertNull(schedule.nextAfter(start(day), zone))
    }

    @Test
    fun alarmDelayDependsOnTimeWindow() {
        assertEquals(90, alarmDelayMinutes(8 * 60, 30))
        assertEquals(90, alarmDelayMinutes(12 * 60, 30))
        assertEquals(90, alarmDelayMinutes(20 * 60, 30))
        assertEquals(30, alarmDelayMinutes(9 * 60 + 15, 30))
    }
}
