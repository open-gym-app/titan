package com.titan.core.domain.model

import java.time.Instant

/**
 * Everything the streak mechanic remembers between sessions.
 *
 * @property currentStreak consecutive weeks in which the user met their weekly goal, per
 *   [com.titan.core.domain.gamification.StreakCalculator].
 * @property longestStreak the best [currentStreak] ever held.
 * @property lastCountedAt when the last session that counted towards the streak finished, or null for a user with no
 *   history.
 * @property weekSessions the sessions counted in the week [lastCountedAt] falls in.
 * @property weekGoalMet whether that week's sessions have met the goal.
 * @property protection the monthly allowance that saves a streak a short week would otherwise have broken.
 */
data class StreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastCountedAt: Instant? = null,
    val weekSessions: Int = 0,
    val weekGoalMet: Boolean = false,
    val protection: StreakProtection = StreakProtection(),
)
