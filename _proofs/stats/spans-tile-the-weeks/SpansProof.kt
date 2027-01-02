// proof:target core/data
package com.titan.core.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `stats/spans-tile-the-weeks` over every short range of weeks, and random ranges of days. */
class SpansProof {

    @Test
    fun `the spans of a range hold each of its weeks once and no other`() {
        for (from in 1L..300L) for (until in from..from + 600L step 7) assertCovers(from, until)
        assertCovers(WeekSpans.FIRST_WEEK, WeekSpans.END_WEEK)
    }

    @Test
    fun `the head, the weeks and the tail hold each moment of the days once`() {
        val random = Random(1)
        repeat(200_000) {
            val start = random.nextLong(-30, 60) + if (it % 2 == 0) 0 else 114_670
            val end = start + random.nextLong(-3, 60)
            val moment = random.nextLong(start - 2, maxOf(start, end) + 2) * DAY + random.nextLong(DAY)
            val range = RollupRange.of(start, end)
            val week = Math.floorDiv(moment + WeekSpans.EPOCH_OFFSET_MILLIS, WeekSpans.WEEK_MILLIS)

            val parts = listOf(
                moment in range.headFrom until range.headUntil,
                week in range.weekFrom until range.weekUntil,
                moment in range.tailFrom until range.tailUntil,
            ).count { held -> held }

            assertEquals("$moment in [$start, $end)", if (moment in start * DAY until end * DAY) 1 else 0, parts)
        }
    }

    private fun assertCovers(
        from: Long,
        until: Long,
    ) {
        val spans = WeekSpans.cover(from, until)
        val weeks = spans.flatMap { span ->
            val length = listOf(1L, 16L, 256L)[(span / WeekSpans.LEVEL_STRIDE).toInt()]
            val block = span % WeekSpans.LEVEL_STRIDE
            block * length until (block + 1) * length
        }
        assertEquals((from until until).toList(), weeks.sorted())
        assertTrue("${spans.size} spans", spans.size <= 60 + (until - from) / 256)
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
