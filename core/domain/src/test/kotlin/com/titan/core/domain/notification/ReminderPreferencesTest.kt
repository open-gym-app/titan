package com.titan.core.domain.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** When the next reminder is due. */
class ReminderPreferencesTest {

    @Test
    fun `a reminder is still due from its time to the end of its day`() {
        val zone = ZoneId.of("Europe/Paris")
        val monday = LocalDate.of(2026, 4, 27)
        val reminders = ReminderPreferences(days = setOf(DayOfWeek.MONDAY), timeOfDay = LocalTime.of(18, 0))
        fun at(
            date: LocalDate,
            hour: Int,
            minute: Int = 0,
        ) = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        val due = at(monday, 18)

        assertFalse(reminders.isStillDue(due, at(monday, 17, 59), zone))
        assertTrue(reminders.isStillDue(due, due, zone))
        assertTrue(reminders.isStillDue(due, at(monday, 23, 59), zone))
        assertTrue(reminders.isStillDue(at(monday.minusWeeks(1), 18), at(monday, 20), zone))
        assertFalse(reminders.isStillDue(due, at(monday.plusDays(1), 0), zone))
        assertFalse(reminders.isStillDue(due + 1, at(monday, 20), zone))
        assertFalse(reminders.copy(days = setOf(DayOfWeek.TUESDAY)).isStillDue(due, at(monday, 20), zone))
    }

    @Test
    fun `a day later this week is this week`() {
        val next = MWF_AT_SIX.nextOccurrence(DayOfWeek.WEDNESDAY, at(MONDAY, 9, 0), PARIS)

        assertEquals(at(MONDAY.plusDays(2), 18, 0), next)
    }

    @Test
    fun `today counts, while the time is still ahead`() {
        val next = MWF_AT_SIX.nextOccurrence(DayOfWeek.MONDAY, at(MONDAY, 9, 0), PARIS)

        assertEquals(at(MONDAY, 18, 0), next)
    }

    @Test
    fun `today has gone once the time has passed`() {
        val next = MWF_AT_SIX.nextOccurrence(DayOfWeek.MONDAY, at(MONDAY, 18, 1), PARIS)

        assertEquals(at(MONDAY.plusWeeks(1), 18, 0), next)
    }

    @Test
    fun `the occurrence being asked from is not the answer to itself`() {
        val next = MWF_AT_SIX.nextOccurrence(DayOfWeek.MONDAY, at(MONDAY, 18, 0), PARIS)

        assertEquals(at(MONDAY.plusWeeks(1), 18, 0), next)
    }

    @Test
    fun `a day need not be one of the chosen ones`() {
        val next = MWF_AT_SIX.nextOccurrence(DayOfWeek.SUNDAY, at(MONDAY, 9, 0), PARIS)

        assertEquals(at(MONDAY.plusDays(6), 18, 0), next)
    }

    @Test
    fun `a reminder in the hour that spring forward deletes still fires that day`() {
        val reminders = ReminderPreferences(days = setOf(DayOfWeek.SUNDAY), timeOfDay = LocalTime.of(2, 30))

        val next = reminders.nextOccurrence(DayOfWeek.SUNDAY, at(LocalDate.of(2025, 3, 29), 9, 0), PARIS)

        assertEquals(LocalDateTime.of(2025, 3, 30, 3, 30), localTimeOf(next))
    }

    @Test
    fun `a reminder in the hour that autumn repeats fires on the day, once`() {
        val reminders = ReminderPreferences(days = setOf(DayOfWeek.SUNDAY), timeOfDay = LocalTime.of(2, 30))

        val occurrences = reminders.nextOccurrences(at(LocalDate.of(2025, 10, 25), 9, 0), PARIS)

        assertEquals(1, occurrences.size)
        assertEquals(LocalDateTime.of(2025, 10, 26, 2, 30), localTimeOf(occurrences.values.single()))
    }

    @Test
    fun `a reminder moved out of the skipped hour is back on its own time a week later`() {
        val reminders = ReminderPreferences(days = setOf(DayOfWeek.SUNDAY), timeOfDay = LocalTime.of(2, 30))

        val next = reminders.nextOccurrence(DayOfWeek.SUNDAY, at(LocalDate.of(2025, 3, 30), 12, 0), PARIS)

        assertEquals(LocalDateTime.of(2025, 4, 6, 2, 30), localTimeOf(next))
    }

    @Test
    fun `a reminder that fired in the repeated hour is not due again the second time round`() {
        val reminders = ReminderPreferences(days = setOf(DayOfWeek.SUNDAY), timeOfDay = LocalTime.of(2, 30))
        val fired = reminders.nextOccurrence(DayOfWeek.SUNDAY, at(LocalDate.of(2025, 10, 26), 0, 0), PARIS)

        val next = reminders.nextOccurrence(DayOfWeek.SUNDAY, fired + 40 * 60_000L, PARIS)

        assertEquals(LocalDateTime.of(2025, 11, 2, 2, 30), localTimeOf(next))
    }

    @Test
    fun `the schedule is wall clock, so it does not move with the zone`() {
        val from = at(MONDAY, 9, 0)

        val paris = MWF_AT_SIX.nextOccurrence(DayOfWeek.MONDAY, from, PARIS)
        val newYork = MWF_AT_SIX.nextOccurrence(DayOfWeek.MONDAY, from, NEW_YORK)

        assertTrue("New York's 18:00 comes six hours after Paris'", newYork > paris)
    }

    @Test
    fun `every chosen day gets an occurrence, keyed by the day it is for`() {
        val occurrences = MWF_AT_SIX.nextOccurrences(at(MONDAY, 9, 0), PARIS)

        assertEquals(MWF_AT_SIX.days, occurrences.keys)
        assertEquals(at(MONDAY, 18, 0), occurrences[DayOfWeek.MONDAY])
        assertEquals(at(MONDAY.plusDays(2), 18, 0), occurrences[DayOfWeek.WEDNESDAY])
        assertEquals(at(MONDAY.plusDays(4), 18, 0), occurrences[DayOfWeek.FRIDAY])
    }

    @Test
    fun `the soonest of them is what the screen names`() {
        assertEquals(at(MONDAY, 18, 0), MWF_AT_SIX.nextOccurrenceOrNull(at(MONDAY, 9, 0), PARIS))
    }

    @Test
    fun `a schedule with no days has no next occurrence and nothing to schedule`() {
        val empty = ReminderPreferences(days = emptySet())

        assertFalse(empty.isSchedulable)
        assertEquals(emptyMap<DayOfWeek, Long>(), empty.nextOccurrences(at(MONDAY, 9, 0), PARIS))
        assertNull(empty.nextOccurrenceOrNull(at(MONDAY, 9, 0), PARIS))
    }

    @Test
    fun `the days come back in the week's order, from the day the week starts on`() {
        assertEquals(
            listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            MWF_AT_SIX.daysFrom(DayOfWeek.MONDAY),
        )
        assertEquals(
            listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            MWF_AT_SIX.daysFrom(DayOfWeek.SUNDAY),
        )
        val weekend = ReminderPreferences(days = setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY))
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), weekend.daysFrom(DayOfWeek.MONDAY))
        assertEquals(listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), weekend.daysFrom(DayOfWeek.SUNDAY))
    }

    @Test
    fun `a reminder cannot be set finer than the minute`() {
        assertThrows(IllegalArgumentException::class.java) {
            ReminderPreferences(timeOfDay = LocalTime.of(18, 0, 30))
        }
    }

    @Test
    fun `the defaults are the wireframe's own schedule`() {
        val defaults = ReminderPreferences()

        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), defaults.days)
        assertEquals(LocalTime.of(18, 0), defaults.timeOfDay)
        assertTrue(defaults.isSchedulable)
    }

    private companion object {
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")

        /** An ordinary Monday, well clear of either daylight-saving boundary. */
        val MONDAY: LocalDate = LocalDate.of(2026, 4, 27)

        val MWF_AT_SIX = ReminderPreferences()

        /** [date] at [hour]:[minute] in Paris, as epoch millis. */
        fun at(
            date: LocalDate,
            hour: Int,
            minute: Int,
        ): Long = instant(LocalDateTime.of(date, LocalTime.of(hour, minute)))

        /** A Paris wall-clock moment as epoch millis. */
        fun instant(at: LocalDateTime): Long = at.atZone(PARIS).toInstant().toEpochMilli()

        /** The other direction: what a Paris clock reads at [epochMillis]. */
        fun localTimeOf(epochMillis: Long): LocalDateTime =
            Instant.ofEpochMilli(epochMillis).atZone(PARIS).toLocalDateTime()
    }
}
