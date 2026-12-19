package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetStages
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.gamification.stage
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetGrowth
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PetRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Grows the active pet from one finished session, once. */
class GrowPetUseCase(
    private val petRepository: PetRepository,
    private val gamificationRepository: GamificationRepository,
    private val history: ReadTrainingHistoryUseCase,
    private val decideEvolution: DecidePetEvolutionUseCase,
) {

    /** Grows the active pet from [sessionId], or only spends the session's claim when [grows] is false. */
    suspend operator fun invoke(
        sessionId: Long,
        grows: Boolean = true,
    ): PetGrowth? {
        if (!grows) {
            withContext(NonCancellable) { gamificationRepository.claimSessionPet(sessionId) }
            return null
        }

        val gain = history.gainFor(sessionId)
        val evolution = petRepository.observeActive().first()?.let { evolutionFor(it, gain, sessionId) }

        return withContext(NonCancellable) {
            if (!gamificationRepository.claimSessionPet(sessionId)) return@withContext null
            if (gain.isNothing) return@withContext null
            petRepository.grow(gain, evolution)?.takeUnless { it.xpGained == 0L && it.statsGained == PetStats.ZERO }
        }
    }

    /** What [pet]'s history decides, if [gain] carries it into a stage that decides something. */
    private suspend fun evolutionFor(
        pet: Pet,
        gain: PetGain,
        sessionId: Long,
    ): PetEvolutionChoice? {
        val after = PetStages.stageForLevel(
            XpCalculator.levelForTotalXp((pet.xp + gain.xp).coerceAtMost(XpCalculator.MAX_TOTAL_XP)),
        )
        val branches = pet.branch == null && after >= PetEvolution.BRANCH_STAGE
        val titans = after == PetStage.TITAN && pet.stage < PetStage.TITAN
        if (!branches && !titans) return null

        val at = history.finishedAtOf(sessionId) ?: return null
        return decideEvolution(pet, at)
    }
}
