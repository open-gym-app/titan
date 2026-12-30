// proof:target core/domain
package com.titan.core.domain.gamification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** `gamification/level-inverts-the-curve`: the curve rises at every level there is, and the level found is settled. */
class LevelProof {

    @Test
    fun `no level costs less than the one before it`() {
        assertEquals(0, XpCalculator.xpRequiredForLevel(1))
        var cost = 0L
        for (level in 2..XpCalculator.MAX_LEVEL + 1) {
            val next = XpCalculator.xpRequiredForLevel(level)
            if (next < cost) throw AssertionError("level $level costs $next, the one before $cost")
            cost = next
        }
    }

    @Test
    fun `the level of a total is the highest it pays for`() {
        val random = Random(1)
        val edges = (1..100_000).flatMap { level -> XpCalculator.xpRequiredForLevel(level).let { listOf(it - 1, it, it + 1) } }
        val totals = edges + List(200_000) { random.nextLong(XpCalculator.MAX_TOTAL_XP) } + XpCalculator.MAX_TOTAL_XP
        for (total in totals.filter { it >= 0 }) {
            val level = XpCalculator.levelForTotalXp(total)
            assertTrue("$total", XpCalculator.xpRequiredForLevel(level) <= total)
            assertTrue("$total", total < XpCalculator.xpRequiredForLevel(level + 1))
        }
    }
}
