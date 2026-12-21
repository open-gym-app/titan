package com.titan.core.ui.chart

/** Which way a figure moved against the period before it. */
enum class ChangeDirection {

    /** More than last period. */
    UP,

    /** Less than last period. */
    DOWN,

    /** The same, to within what the figure is drawn to. */
    NONE,
    ;

    companion object {

        /**
         * Which way [delta] points, treating anything under [tolerance] as no change at all.
         *
         * @param tolerance the smallest move worth reporting, in [delta]'s own units.
         */
        fun of(
            delta: Double,
            tolerance: Double = DEFAULT_TOLERANCE,
        ): ChangeDirection =
            when {
                delta > tolerance -> UP
                delta < -tolerance -> DOWN
                else -> NONE
            }

        private const val DEFAULT_TOLERANCE = 0.01
    }
}
