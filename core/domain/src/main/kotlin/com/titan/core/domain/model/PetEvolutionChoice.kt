package com.titan.core.domain.model

/**
 * What a pet's history decided about its evolution, for the write that stores it.
 *
 * Read before the write and applied inside it only where it is due: [branch] when the pet enters
 * [PetStage.ADULT] with none, [steadfast] when it enters [PetStage.TITAN]. Neither is ever changed
 * once stored.
 */
data class PetEvolutionChoice(
    val branch: PetBranch,
    val steadfast: Boolean,
)
