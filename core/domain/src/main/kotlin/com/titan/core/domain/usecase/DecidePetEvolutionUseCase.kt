package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.PetBranchRules
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetLean

/** What [PetBranchRules] decide for a pet, read off its training history as of one moment. */
class DecidePetEvolutionUseCase(private val history: TrainingHistory) {

    /** The branch and the steadfast mark [pet] earns by [at]. */
    suspend operator fun invoke(
        pet: Pet,
        at: Long,
    ): PetEvolutionChoice {
        val hatched = pet.hatchedAt.toEpochMilli()
        return PetEvolutionChoice(
            branch = pet.branch ?: PetBranchRules.pick(window(hatched, at), pet.stats),
            steadfast = PetBranchRules.isSteadfast(hatched, at, history.finishedAt(hatched, at)),
        )
    }

    /** Which way [pet] leans as of [at]: the branch the same window would pick now, and why. */
    suspend fun lean(
        pet: Pet,
        at: Long,
    ): PetLean = PetBranchRules.lean(window(pet.hatchedAt.toEpochMilli(), at), pet.stats)

    private suspend fun window(
        hatched: Long,
        at: Long,
    ) = history(maxOf(hatched, at - PetBranchRules.WINDOW.toMillis()), at)
}
