package com.titan.core.domain.model

/** One kilogram in milligrams. */
const val MILLIGRAMS_PER_KILOGRAM: Double = 1_000_000.0

/** One pound in milligrams. */
const val MILLIGRAMS_PER_POUND: Double = 453_592.37

/** How many milligrams one of this system's display units is. */
val UnitSystem.milligramsPerUnit: Double
    get() = when (this) {
        UnitSystem.METRIC -> MILLIGRAMS_PER_KILOGRAM
        UnitSystem.IMPERIAL -> MILLIGRAMS_PER_POUND
    }
