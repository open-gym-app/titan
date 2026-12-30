// proof:target core/domain
package com.titan.core.domain.notification

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** `reminders/next-is-first-due` around every clock change of every zone. */
class NextOccurrenceProof {

    @Test
    fun `the next reminder is the first one due after now`() {
        var checked = 0
        for (zone in ZoneId.getAvailableZoneIds().sorted().map(ZoneId::of)) {
            for (change in changes(zone)) {
                for (hour in -30L..30L) {
                    val now = change.plusSeconds(hour * 3_600 + 600)
                    val today = now.atZone(zone).toLocalDate()
                    for (time in TIMES) {
                        for (day in listOf(today.dayOfWeek, today.minusDays(1).dayOfWeek, today.plusDays(1).dayOfWeek)) {
                            val due = (-10L..10L).map(today::plusDays)
                                .filter { it.dayOfWeek == day }
                                .map { due(it, time, zone) }
                                .filter { it > now.toEpochMilli() }
                                .min()

                            val next = ReminderPreferences(setOf(day), time).nextOccurrence(day, now.toEpochMilli(), zone)

                            assertEquals("$zone, $time on $day after $now", due, next)
                            checked++
                        }
                    }
                }
            }
        }
        assertEquals("no clock change was checked", true, checked > 0)
    }

    private fun changes(zone: ZoneId): List<Instant> =
        generateSequence(zone.rules.nextTransition(START)) { zone.rules.nextTransition(it.instant) }
            .map { it.instant }
            .takeWhile { it < END }
            .toList()

    private fun due(
        date: LocalDate,
        time: LocalTime,
        zone: ZoneId,
    ): Long = date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    private companion object {
        val START: Instant = Instant.parse("2024-01-01T00:00:00Z")
        val END: Instant = Instant.parse("2031-01-01T00:00:00Z")
        val TIMES = listOf(LocalTime.of(0, 0), LocalTime.of(0, 30), LocalTime.of(2, 30), LocalTime.of(18, 0), LocalTime.of(23, 59))
    }
}
