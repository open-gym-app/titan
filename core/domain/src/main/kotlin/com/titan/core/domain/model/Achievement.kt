package com.titan.core.domain.model

/**
 * One milestone the user can unlock, as data: a metric, and how much of it is enough.
 *
 * @property id the stable key the unlock is stored under and carried on [XpEvent.AchievementUnlocked].
 * @property metric what the milestone is measured in.
 * @property threshold how much of [metric] unlocks it.
 */
data class Achievement(
    val id: String,
    val metric: AchievementMetric,
    val threshold: Int,
) {

    init {
        require(threshold >= 1) { "an achievement threshold must be at least 1, was $threshold for $id" }
    }

    /** Whether [progress] has reached this milestone. */
    fun isUnlockedBy(progress: AchievementProgress): Boolean = progress.valueOf(metric) >= threshold
}
