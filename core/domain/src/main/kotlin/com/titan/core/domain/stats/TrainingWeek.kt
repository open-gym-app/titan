package com.titan.core.domain.stats

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** The week the progression aggregates are bucketed by: Monday to Sunday, UTC. */
object TrainingWeek {

    /** ISO-8601's first day, and the day every bucket in this codebase opens on. */
    val FIRST_DAY: DayOfWeek = DayOfWeek.MONDAY

    /** Days to a week. */
    const val DAYS: Long = 7

    /** The Monday that opens [date]'s week. */
    fun startOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(FIRST_DAY))

    /**
     * [period] widened to the whole weeks it touches: back to the Monday that opens its first week, forward to the
     * Sunday that closes its last.
     */
    fun snap(period: ClosedRange<LocalDate>): ClosedRange<LocalDate> {
        require(!period.isEmpty()) { "a training period must not be empty: $period" }
        return startOf(period.start)..startOf(period.endInclusive).plusDays(DAYS - 1)
    }

    /** The Monday of every week in [period], ascending, [period] having been [snap]ped first. */
    fun startsIn(period: ClosedRange<LocalDate>): List<LocalDate> {
        val weeks = snap(period)
        return generateSequence(weeks.start) { it.plusDays(DAYS) }
            .takeWhile { it <= weeks.endInclusive }
            .toList()
    }

    /** How many whole weeks [period] spans once [snap]ped. */
    fun countIn(period: ClosedRange<LocalDate>): Int {
        val weeks = snap(period)
        val count = ChronoUnit.DAYS.between(weeks.start, weeks.endInclusive) / DAYS + 1
        return count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /**
     * The period of the same length ending the day before [period] opens — what "vs prev" on the progression screen
     * compares against.
     *
     * Proof: `stats/periods-tile`.
     */
    fun preceding(period: ClosedRange<LocalDate>): ClosedRange<LocalDate> {
        val weeks = snap(period)
        val length = countIn(weeks) * DAYS
        return weeks.start.minusDays(length)..weeks.start.minusDays(1)
    }

    /**
     * The trailing window of [weeks] whole weeks ending with the one [endingOn] falls in — the shape the consistency
     * metric is read over ("days trained per week, last 12 weeks").
     *
     * Proof: `stats/periods-tile`.
     */
    fun trailing(
        weeks: Int,
        endingOn: LocalDate,
    ): ClosedRange<LocalDate> {
        require(weeks > 0) { "a trailing window must span at least one week: $weeks" }
        val last = startOf(endingOn)
        return last.minusDays((weeks - 1) * DAYS)..last.plusDays(DAYS - 1)
    }
}
