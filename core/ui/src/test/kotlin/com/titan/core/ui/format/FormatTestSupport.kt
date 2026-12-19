package com.titan.core.ui.format

import com.titan.core.domain.model.SetType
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
): WorkoutSet =
    WorkoutSet(
        sessionExerciseId = 1,
        setNumber = 1,
        reps = 8,
        weight = weight,
        distance = distance,
        setType = SetType.NORMAL,
        completedAt = 0,
        isCompleted = true,
        createdAt = 0,
        updatedAt = 0,
    )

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
