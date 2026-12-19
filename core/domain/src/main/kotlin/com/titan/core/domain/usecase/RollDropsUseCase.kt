package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Drops
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/** Rolls the drop of every level-up and achievement the user has reached and not yet rolled. */
class RollDropsUseCase(
    private val gamificationRepository: GamificationRepository,
    private val unlockRepository: UnlockRepository,
    private val clock: Clock = Clock.SYSTEM,
) {

    /**
     * @param at the moment the drops are stamped with: when the session just processed finished, or now.
     * @return the keys this call dropped, in the order they were rolled.
     */
    suspend operator fun invoke(at: Long = clock.nowMillis()): List<String> {
        val level = gamificationRepository.observeProgress().first()?.level ?: XpCalculator.FIRST_LEVEL
        val achievements = gamificationRepository.observeUnlockedAchievements().first()
        val claimed = unlockRepository.claimedEvents()
        return Drops.eventsReached(level, achievements)
            .filter { it.key !in claimed }
            .mapNotNull { event ->
                val result = unlockRepository.claimDrop(event, at) { owned -> Drops.roll(event, owned)?.key }
                (result as? UnlockRepository.ClaimResult.Rolled)?.key
            }
    }
}
