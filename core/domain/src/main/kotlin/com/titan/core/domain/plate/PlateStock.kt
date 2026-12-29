package com.titan.core.domain.plate

/**
 * One plate denomination, and how many pairs of it the user can get to.
 *
 * @property weight what one plate weighs, in milligrams.
 * @property pairs how many pairs are available, from none to [MAX_PAIRS].
 */
data class PlateStock(
    val weight: Long,
    val pairs: Int,
) {
    init {
        require(weight in MIN_PLATE_WEIGHT..MAX_PLATE_WEIGHT) {
            "a plate must weigh between $MIN_PLATE_WEIGHT and $MAX_PLATE_WEIGHT mg, was $weight"
        }
        require(pairs in 0..MAX_PAIRS) { "a plate count must be 0..$MAX_PAIRS pairs, was $pairs" }
    }

    /** What every pair of this plate adds to the bar, which is twice what one weighs. */
    val totalWeight: Long get() = weight * pairs * PLATES_PER_PAIR

    companion object {

        /** Both plates of a pair. */
        const val PLATES_PER_PAIR: Int = 2

        /** The lightest plate this app admits: 0.1 kg. */
        const val MIN_PLATE_WEIGHT: Long = 100_000L

        /** The heaviest: 100 kg, comfortably above the 50 kg plates a strongman gym stocks. */
        const val MAX_PLATE_WEIGHT: Long = 100_000_000L

        /** The most pairs of one size an inventory holds. */
        const val MAX_PAIRS: Int = 20
    }
}
