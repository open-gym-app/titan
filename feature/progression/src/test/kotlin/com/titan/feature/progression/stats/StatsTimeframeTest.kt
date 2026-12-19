package com.titan.feature.progression.stats

import com.titan.core.domain.stats.TrainingWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The window each timeframe resolves to. */
class StatsTimeframeTest {

    @Test
    fun `a fixed-length window ends today and counts back inclusively`() {
        val period = StatsTimeframe.MONTH.period(TODAY)

        assertEquals(LocalDate.of(2026, 3, 30), period.start)
        assertEquals(TODAY, period.endInclusive)
    }

    @Test
    fun `all time opens on the day the user first trained`() {
        val firstDay = LocalDate.of(2024, 1, 15)

        val period = StatsTimeframe.ALL.period(TODAY, firstTrainingDay = firstDay)

        assertEquals(firstDay, period.start)
        assertEquals(TODAY, period.endInclusive)
    }

    @Test
    fun `all time is today alone for a user with no history to open on`() {
        val period = StatsTimeframe.ALL.period(TODAY, firstTrainingDay = null)

        assertEquals(TODAY..TODAY, period.start..period.endInclusive)
        assertTrue(period.start <= period.endInclusive)
    }

    @Test
    fun `all time ignores a first training day in the future`() {
        val period = StatsTimeframe.ALL.period(TODAY, firstTrainingDay = TODAY.plusDays(30))

        assertTrue(period.start <= period.endInclusive)
    }

    @Test
    fun `all time opens no earlier than 1970, however old the first training day reads`() {
        val ancient = LocalDate.ofEpochDay(-100_000_000_000_000_000L / 86_400_000L)

        val period = StatsTimeframe.ALL.period(TODAY, firstTrainingDay = ancient)

        assertEquals(LocalDate.ofEpochDay(0), period.start)
        assertTrue(TrainingWeek.startsIn(period).size < 3_000)
    }

    @Test
    fun `the shortest window spans two weekly buckets on every day but Sunday`() {
        assertEquals(2, TrainingWeek.countIn(TrainingWeek.snap(StatsTimeframe.WEEK.period(TODAY))))

        val sunday = LocalDate.of(2026, 4, 26)
        assertEquals(1, TrainingWeek.countIn(TrainingWeek.snap(StatsTimeframe.WEEK.period(sunday))))
    }

    @Test
    fun `every timeframe resolves to a period the aggregates accept`() {
        StatsTimeframe.entries.forEach { timeframe ->
            val period = timeframe.period(TODAY, firstTrainingDay = LocalDate.of(2024, 1, 15))

            assertTrue(timeframe.name, TrainingWeek.countIn(period) >= 1)
        }
    }

    private companion object {
        /** A Tuesday. */
        val TODAY: LocalDate = LocalDate.of(2026, 4, 28)
    }
}
