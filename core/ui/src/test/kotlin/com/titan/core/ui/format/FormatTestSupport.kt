package com.titan.core.ui.format

import com.titan.core.domain.fake.aSet
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.WorkoutSet
import java.util.Locale

/** Runs [block] with [locale] as the default, restoring the previous one afterwards. */
fun withLocale(
    locale: Locale,
    block: () -> Unit,
) {
    val previous = Locale.getDefault()
    Locale.setDefault(locale)
    try {
        block()
    } finally {
        Locale.setDefault(previous)
    }
}

/** The locales every formatter is asserted under: the one the app is written in and the two it is translated into. */
val FORMATTING_LOCALES: List<Locale> = listOf(
    Locale.US,
    Locale.FRANCE,
    Locale.forLanguageTag("pt-BR"),
)

/** A completed strength set carrying [weight] milligrams and [distance] centimetres. */
fun strengthSet(
    weight: Long? = null,
    distance: Long? = null,
): WorkoutSet = aSet(reps = 8, weight = weight, distance = distance, isCompleted = true)

/**
 * The weights a gym can actually load, in [unitSystem]'s own units — the "realistic gym values" the round-trip property
 * is asserted over.
 */
fun loadableWeights(unitSystem: UnitSystem): List<Double> {
    val step = unitSystem.smallestPlateIncrement
    val steps = (unitSystem.roundTripCeiling / step).toInt()
    return (0..steps).map { it * step }
}

/** Past any lift a user logs: 300 kg, or 660 lb. */
private val UnitSystem.roundTripCeiling: Double
    get() = when (this) {
        UnitSystem.METRIC -> 300.0
        UnitSystem.IMPERIAL -> 660.0
    }

/**
 * The finest step a well-stocked gym can make, from its smallest micro-plates: 0.25 kg plates in pairs, or 0.625 lb
 * ones.
 */
internal val UnitSystem.smallestPlateIncrement: Double
    get() = when (this) {
        UnitSystem.METRIC -> 0.5
        UnitSystem.IMPERIAL -> 1.25
    }
