package com.yourname.medreminder.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pure date logic with no Android classes, so it can be unit tested. */
data class Schedule(val startDate: Long, val endDate: Long?, val minutes: List<Int>)

data class Occurrence(val date: Long, val minuteOfDay: Int, val at: Long)

/** A time skipped by a daylight-saving change is moved forward by java.time, not lost. */
private fun millisOf(date: Long, minute: Int, zone: ZoneId): Long =
    LocalDate.ofEpochDay(date).atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()

private fun dayOf(millis: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

/** All doses in (after, until], oldest first. */
fun Schedule.occurrences(after: Long, until: Long, zone: ZoneId): List<Occurrence> {
    if (until <= after) return emptyList()
    val first = maxOf(startDate, dayOf(after, zone) - 1)
    val last = minOf(endDate ?: Long.MAX_VALUE, dayOf(until, zone) + 1)
    return (first..last)
        .flatMap { day -> minutes.map { Occurrence(day, it, millisOf(day, it, zone)) } }
        .filter { it.at > after && it.at <= until }
        .sortedBy { it.at }
}

/** Time of the first dose strictly after [after], or null if the course has ended. */
fun Schedule.nextAfter(after: Long, zone: ZoneId): Long? {
    val first = maxOf(startDate, dayOf(after, zone) - 1)
    val last = minOf(endDate ?: Long.MAX_VALUE, first + 2)
    return (first..last)
        .flatMap { day -> minutes.map { millisOf(day, it, zone) } }
        .filter { it > after }
        .minOrNull()
}

/** Minutes after the dose time at which the alarm rings. */
fun alarmDelayMinutes(minuteOfDay: Int, otherTimesDelay: Int): Int = when (minuteOfDay) {
    // Morning, Afternoon and Night are 2-hour windows: ring 30 minutes before the end.
    8 * 60, 12 * 60, 20 * 60 -> 90
    else -> otherTimesDelay
}
