package com.titan.core.domain.model

import com.titan.core.domain.gamification.XpCalculator
import java.time.Instant

/**
 * Where the user stands: the points they have banked, the level those buy, and the streak they are on.
 *
 * @property totalXp lifetime points, only ever added to.
 * @property level the level [totalXp] buys, as stored.
 * @property currentStreak consecutive weeks that met the weekly goal as of the last counted session.
 * @property longestStreak the best [currentStreak] ever reached.
 * @property lastCountedAt when the last session that counted towards the streak finished, or null for a user with no
 *   streak history.
 * @property weekGoalMet whether the week [lastCountedAt] falls in has met its goal.
 */
data class UserProgress(
    val totalXp: Long = 0,
    val level: Int = XpCalculator.FIRST_LEVEL,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastCountedAt: Instant? = null,
    val weekGoalMet: Boolean = false,
) {

    /** Points earned since [level] was reached. */
    val xpIntoLevel: Long
        get() = (totalXp - XpCalculator.xpRequiredForLevel(level)).coerceIn(0, xpForNextLevel.coerceAtLeast(0))

    /** Points from [level] to the next. */
    val xpForNextLevel: Long
        get() = XpCalculator.xpToNextLevel(level).toLong()

    /** How far into the current level, `0f..1f`. */
    val levelFraction: Float
        get() = when {
            xpForNextLevel <= 0 -> 1f
            else -> (xpIntoLevel.toFloat() / xpForNextLevel).coerceIn(0f, 1f)
        }
}
