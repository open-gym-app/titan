// proof:target core/domain
package com.titan.core.domain.gamification

import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.StreakResult
import com.titan.core.domain.model.StreakState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/** `gamification/streak-only-counts-forward` over random histories and goals. */
class StreakProof {

    @Test
    fun `every session keeps the streak consistent`() {
        val random = Random(1)
        repeat(4_000) {
            var state = StreakState()
            var at = START
            val goal = random.nextInt(1, 8)
            repeat(80) {
                at += random.nextLong(-DAY / 2, DAY * random.nextInt(1, 12))
                val finished = Instant.ofEpochMilli(at)
                val anchor = state.lastCountedAt
                val update = StreakCalculator.advance(state, finished, goal)
                val next = update.state
                if (anchor != null && !finished.isAfter(anchor)) {
                    assertEquals(state, next)
                    return@repeat
                }
                assertTrue(next.currentStreak in 0..next.longestStreak && next.longestStreak >= state.longestStreak)
                assertTrue(next.currentStreak <= state.currentStreak + 1)
                if (next.currentStreak > state.currentStreak) assertTrue(next.weekGoalMet && next.weekSessions >= goal)
                assertTrue(next.protection.remaining in 0..StreakProtection.MONTHLY_ALLOWANCE)
                assertEquals(update.result is StreakResult.Protected, next.protection.lastConsumedAt != state.protection.lastConsumedAt)
                state = next
            }
        }
    }

    private companion object {
        const val DAY = 86_400_000L
        const val START = 1_750_000_000_000L
    }
}
