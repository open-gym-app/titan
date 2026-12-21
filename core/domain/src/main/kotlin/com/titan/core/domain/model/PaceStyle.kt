package com.titan.core.domain.model

/**
 * How an exercise reads how fast it was done: a pace per kilometre or mile, a pace per hundred metres or yards, or a
 * speed.
 */
enum class PaceStyle {
    /** Time per kilometre or per mile: `5:27 /km`. */
    PACE,

    /** Time per hundred metres or per hundred yards: `1:45 /100 m`. */
    SWIM_PACE,

    /** Distance per hour: `30.0 km/h`. */
    SPEED,
    ;

    companion object {

        /** The names of the `tag` rows that choose a style, as the seed writes them. */
        const val SPEED_TAG: String = "SPEED"
        const val SWIM_TAG: String = "SWIM"

        /** Both tag names, for a query that reads only the rows that matter here. */
        val TAG_NAMES: List<String> = listOf(SPEED_TAG, SWIM_TAG)

        /** The style an exercise carrying [tagNames] reads in. */
        fun of(tagNames: Collection<String>): PaceStyle =
            when {
                SPEED_TAG in tagNames -> SPEED
                SWIM_TAG in tagNames -> SWIM_PACE
                else -> PACE
            }
    }
}
