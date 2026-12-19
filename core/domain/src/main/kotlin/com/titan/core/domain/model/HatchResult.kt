package com.titan.core.domain.model

/** What came of asking to hatch one drop row. */
sealed interface HatchResult {

    /** The row was an unhatched egg, and [pet] is what came out of it. */
    data class Hatched(val pet: Pet) : HatchResult

    /** A pet already names this row. */
    data class AlreadyHatched(val pet: Pet) : HatchResult

    /** The row exists and is something other than an egg. */
    data object NotAnEgg : HatchResult

    /** There is no such row. */
    data object NotFound : HatchResult
}

/**
 * What the store did with a hatch.
 *
 * @property pet the pet that names the egg now.
 * @property isNew false when another call had already hatched this egg and [pet] is that call's.
 */
data class HatchedPet(
    val pet: Pet,
    val isNew: Boolean,
)
