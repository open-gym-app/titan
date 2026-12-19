package com.titan.feature.progression.achievements

import androidx.compose.runtime.Immutable
import com.titan.core.domain.gamification.AchievementTier
import com.titan.core.domain.gamification.tier
import com.titan.core.domain.model.Achievement

/**
 * Everything the achievements screen draws.
 *
 * @property entries every achievement in the catalogue, marked held or not, in catalogue order.
 * @property isLoading the first read has not answered, and the screen draws nothing while it is set.
 */
@Immutable
data class AchievementsUiState(
    val entries: List<AchievementEntry> = emptyList(),
    val isLoading: Boolean = true,
) {

    /** How many the user holds. */
    val unlockedCount: Int get() = entries.count(AchievementEntry::isUnlocked)

    /** The most recently earned medal, or null when the user holds none. */
    val latest: AchievementEntry?
        get() = entries.withIndex()
            .filter { (_, entry) -> entry.isUnlocked }
            .maxWithOrNull(compareBy({ (_, entry) -> entry.unlockedAt ?: Long.MIN_VALUE }, IndexedValue<*>::index))
            ?.value
}

/**
 * One cell of the grid: a catalogue entry and whether it is held.
 *
 * @property achievement the catalogue entry.
 * @property isUnlocked whether the user holds it.
 * @property unlockedAt when it was earned, in epoch milliseconds, or null while it is locked.
 * @property tier which metal it is struck in, read off the catalogue ladder.
 */
@Immutable
data class AchievementEntry(
    val achievement: Achievement,
    val isUnlocked: Boolean,
    val unlockedAt: Long? = null,
    val tier: AchievementTier = achievement.tier(),
)
