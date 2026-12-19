package com.titan.core.domain.plate

import kotlin.math.abs

/**
 * What [PlateCalculator] answers: either the target cannot be built at all, or here is what goes on each end of the bar
 * and here is how close that gets.
 */
sealed interface PlateSolution {

    /** The weight the user asked for, in milligrams. */
    val target: Long

    /** The empty bar it was to be built on, in milligrams. */
    val barWeight: Long

    /** The target is lighter than the empty bar. */
    data class BelowBar(
        override val target: Long,
        override val barWeight: Long,
    ) : PlateSolution

    /**
     * The bar, loaded — with [shortfall] saying how much of the target the rack could not make.
     *
     * @property perSide what goes on one end, heaviest first, as counts of each size.
     */
    data class Loaded(
        override val target: Long,
        override val barWeight: Long,
        val perSide: List<PlateCount>,
    ) : PlateSolution {

        /** What one end of the bar carries. */
        val perSideWeight: Long = perSide.sumOf { it.totalWeight }

        /** What the bar actually weighs once loaded: the bar, plus both ends. */
        val achieved: Long = barWeight + perSideWeight * PlateStock.PLATES_PER_PAIR

        /** How much of the target is missing, in milligrams. */
        val shortfall: Long =
            (target - achieved).takeIf { abs(it) > WEIGHT_TOLERANCE } ?: 0L

        /** The target was hit. */
        val isExact: Boolean = shortfall == 0L

        /** The bar goes on the rack naked. */
        val isBarOnly: Boolean = perSide.isEmpty()
    }

    companion object {

        /** How far a loading may sit from the target and still count as hitting it, in milligrams: one gram. */
        const val WEIGHT_TOLERANCE: Long = 1_000L
    }
}

/**
 * A number of plates of one size, on one end of the bar.
 *
 * @property weight what one of them weighs, in milligrams.
 * @property count how many go on this end.
 */
data class PlateCount(
    val weight: Long,
    val count: Int,
) {
    init {
        require(count > 0) { "a plate count in a solution must be positive, was $count" }
    }

    /** What this many plates of this size add to one end of the bar. */
    val totalWeight: Long get() = weight * count
}
