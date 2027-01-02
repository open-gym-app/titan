package com.titan.core.domain.notification

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * When the user has asked to be told to train: which days, and at what time on them.
 *
 * @param days the weekdays a reminder fires on.
 * @param timeOfDay the time on each of them.
 */
data class ReminderPreferences(
    val days: Set<DayOfWeek> = DEFAULT_DAYS,
    val timeOfDay: LocalTime = DEFAULT_TIME,
) {
    init {
        require(timeOfDay.second == 0 && timeOfDay.nano == 0) {
            "a reminder is set to the minute, was $timeOfDay"
        }
    }

    /** Whether there is anything to schedule. */
    val isSchedulable: Boolean get() = days.isNotEmpty()

    /** The days in calendar order, starting from [weekStart]. */
    fun daysFrom(weekStart: DayOfWeek): List<DayOfWeek> =
        (0 until DAYS_PER_WEEK)
            .map { offset -> weekStart.plus(offset.toLong()) }
            .filter { it in days }

    /**
     * The next moment a reminder for [day] is due, as epoch millis UTC. Each date has one, at the first [timeOfDay] of
     * the date, or as much later as the clock skips.
     *
     * Proof: `reminders/next-is-first-due`.
     *
     * @param day the weekday to look for.
     * @param afterMillis the moment to search from, normally now.
     * @param zone the zone the user's wall clock is in.
     */
    fun nextOccurrence(
        day: DayOfWeek,
        afterMillis: Long,
        zone: ZoneId,
    ): Long {
        val yesterday = Instant.ofEpochMilli(afterMillis).atZone(zone).toLocalDate().minusDays(1)

        return generateSequence(yesterday.with(TemporalAdjusters.nextOrSame(day))) { it.plusWeeks(1) }
            .map { date -> date.atTime(timeOfDay).atZone(zone).toInstant().toEpochMilli() }
            .first { it > afterMillis }
    }

    /**
     * Whether a reminder that fell due from [sinceMillis] to [nowMillis] is still worth showing: one of today, in [zone].
     */
    fun isStillDue(
        sinceMillis: Long,
        nowMillis: Long,
        zone: ZoneId,
    ): Boolean {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val due = today.atTime(timeOfDay).atZone(zone).toInstant().toEpochMilli()
        return today.dayOfWeek in days && due in sinceMillis..nowMillis
    }

    /** Every enabled day's next occurrence, keyed by the day it belongs to. */
    fun nextOccurrences(
        afterMillis: Long,
        zone: ZoneId,
    ): Map<DayOfWeek, Long> = days.associateWith { nextOccurrence(it, afterMillis, zone) }

    /** The soonest of them, or null when no day is chosen. */
    fun nextOccurrenceOrNull(
        afterMillis: Long,
        zone: ZoneId,
    ): Long? = nextOccurrences(afterMillis, zone).values.minOrNull()

    companion object {

        /** Monday, Wednesday and Friday. */
        val DEFAULT_DAYS: Set<DayOfWeek> =
            setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)

        /** Six in the evening: after work, before the gym empties. */
        val DEFAULT_TIME: LocalTime = LocalTime.of(18, 0)

        private const val DAYS_PER_WEEK = 7
    }
}
