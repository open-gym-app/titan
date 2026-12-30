package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.model.Achievement
import com.titan.core.domain.model.AchievementMetric
import com.titan.core.domain.model.AchievementProgress
import com.titan.core.domain.model.AchievementUnlock
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.repository.GamificationRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Unlocks every achievement a finished session newly qualifies the user for, and pays each one's XP. Runs after PR
 * detection and after the streak update.
 */
class AchievementTriggerUseCase(
    private val gamificationRepository: GamificationRepository,
    private val awardXp: AwardXpUseCase,
    private val catalogue: List<Achievement> = Achievements.ALL,
) {

    /**
     * Unlocks whatever [progress] newly qualifies for, in [catalogue] order, and returns the unlocks that happened
     * here.
     *
     * @param unlockedAt when the qualifying session finished, stamped on the unlock.
     * @param into where each unlock lands as it happens, and what is returned.
     */
    suspend operator fun invoke(
        progress: AchievementProgress,
        unlockedAt: Instant,
        into: MutableList<AchievementUnlock> = mutableListOf(),
    ): List<AchievementUnlock> {
        val alreadyUnlocked = gamificationRepository.unlockedAchievementIds()
        catalogue
            .filter { it.id !in alreadyUnlocked && it.isUnlockedBy(progress) }
            .forEach { achievement -> unlock(achievement, unlockedAt)?.let { into += it } }
        return into
    }

    /**
     * How much of [metric] unlocks everything measured in it: a count held at this unlocks what the whole one does.
     *
     * Proof: `gamification/capped-count-unlocks-the-same`.
     */
    fun enoughOf(metric: AchievementMetric): Int =
        catalogue.filter { it.metric == metric }.maxOfOrNull(Achievement::threshold) ?: 0

    /** The unlock, or null when the row was already there. */
    private suspend fun unlock(
        achievement: Achievement,
        unlockedAt: Instant,
    ): AchievementUnlock? =
        withContext(NonCancellable) {
            if (!gamificationRepository.unlockAchievement(achievement.id, unlockedAt)) {
                return@withContext null
            }
            AchievementUnlock(
                achievement = achievement,
                unlockedAt = unlockedAt,
                xp = awardXp(XpEvent.AchievementUnlocked(achievement.id)),
            )
        }
}
