package com.titan.core.domain.model

/** What a pet's history decided about its evolution, for the write that stores it. */
data class PetEvolutionChoice(
    val branch: PetBranch,
    val steadfast: Boolean,
)
