// proof:target core/domain
package com.titan.core.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** `stats/periods-tile` for every period of up to 60 days opening in a month. */
class PeriodProof {

    @Test
    fun `the period before ends where this one starts, and is as long`() {
        for (first in 20_000L until 20_031L) {
            for (length in 0L..60L) {
                val period = LocalDate.ofEpochDay(first)..LocalDate.ofEpochDay(first + length)
                val weeks = TrainingWeek.snap(period)
                val before = TrainingWeek.preceding(period)
                assertEquals(weeks.start, before.endInclusive.plusDays(1))
                assertEquals(TrainingWeek.countIn(period), TrainingWeek.countIn(before))
                assertEquals(before, TrainingWeek.snap(before))
                assertEquals(TrainingWeek.countIn(period), TrainingWeek.startsIn(period).size)
            }
        }
    }

    @Test
    fun `a trailing window spans the weeks asked for`() {
        for (day in 20_000L until 20_031L) {
            for (weeks in 1..60) {
                val last = LocalDate.ofEpochDay(day)
                val window = TrainingWeek.trailing(weeks, endingOn = last)
                assertEquals(weeks, TrainingWeek.countIn(window))
                assertEquals(window, TrainingWeek.snap(window))
                assertTrue(last in window)
            }
        }
    }
}
