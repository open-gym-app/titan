package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.gamification.stage
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.TrainedSession
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Decides the evolution of every pet that reached its branch stage before branches existed — an install upgraded past
 * schema 3, or a backup from before it restored — and stores it.
 */
class SettlePetEvolutionUseCase(
    private val petRepository: PetRepository,
    private val history: ReadTrainingHistoryUseCase,
    private val decideEvolution: DecidePetEvolutionUseCase,
    private val clock: Clock = Clock.SYSTEM,
) {

    /** @return how many pets it settled. */
    suspend operator fun invoke(): Int {
        val unsettled = petRepository.observeAll().first().filter(PetEvolution::isUnsettled)
        val now = clock.nowMillis()
        return unsettled.count { pet ->
            val sessions = history(pet.hatchedAt.toEpochMilli(), now)
            val branchAt = reached(sessions, PetEvolution.BRANCH_STAGE) ?: now
            val titanAt = reached(sessions, PetStage.TITAN) ?: now
            val choice = PetEvolutionChoice(
                branch = decideEvolution(pet, branchAt).branch,
                steadfast = pet.stage == PetStage.TITAN && decideEvolution(pet, titanAt).steadfast,
            )
            petRepository.settleEvolution(pet.id, choice)
        }
    }

    /** When [sessions], replayed, took a pet to [stage]. */
    private fun reached(
        sessions: List<TrainedSession>,
        stage: PetStage,
    ): Long? {
        val threshold = XpCalculator.xpRequiredForLevel(stage.fromLevel)
        var xp = 0L
        return sessions.firstOrNull {
            xp += it.gain.xp
            xp >= threshold
        }?.completedAt
            ?: sessions.lastOrNull()?.completedAt
    }
}
