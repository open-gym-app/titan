package com.titan.core.domain.model

import java.time.Instant

/**
 * An achievement the user holds, and when they earned it.
 *
 * @property achievementId the stable catalogue key, as stored.
 * @property unlockedAt when the milestone was earned.
 */
data class UnlockedAchievement(
    val achievementId: String,
    val unlockedAt: Instant,
)
