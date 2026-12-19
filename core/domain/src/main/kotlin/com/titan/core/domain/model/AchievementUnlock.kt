package com.titan.core.domain.model

import java.time.Instant

/**
 * An achievement that was just unlocked, and the XP that unlocking it paid.
 *
 * @property achievement which milestone, catalogue entry and all.
 * @property unlockedAt when it was earned.
 * @property xp what the unlock was worth and where it left the user.
 */
data class AchievementUnlock(
    val achievement: Achievement,
    val unlockedAt: Instant,
    val xp: XpAward,
)
