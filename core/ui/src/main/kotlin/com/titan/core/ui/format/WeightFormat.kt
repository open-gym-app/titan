package com.titan.core.ui.format

import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.milligramsPerUnit
import com.titan.core.ui.theme.LocalUnitSystem
import kotlin.math.roundToLong

/** How many decimals a weight is shown to. */
private const val WEIGHT_FRACTION_DIGITS = 2

/** How many decimals a projected weight is shown to. */
private const val ESTIMATE_FRACTION_DIGITS = 0

/** The CLDR unit a weight in this system is a quantity of. */
val UnitSystem.weightUnit: MeasureUnit
    get() = when (this) {
        UnitSystem.METRIC -> MeasureUnit.KILOGRAM
        UnitSystem.IMPERIAL -> MeasureUnit.POUND
    }

/** `kg` or `lb`, as the locale writes them. */
val UnitSystem.weightSuffix: String
    get() = unitSymbol(weightUnit)

/** The step a loaded bar actually moves in: a pair of 1.25 kg plates, or a pair of 2.5 lb ones. */
val UnitSystem.plateIncrement: Double
    get() = when (this) {
        UnitSystem.METRIC -> 2.5
        UnitSystem.IMPERIAL -> 5.0
    }

/**
 * The finest step a well-stocked gym can make, from its smallest micro-plates: 0.25 kg plates in pairs, or 0.625 lb
 * ones.
 */
val UnitSystem.smallestPlateIncrement: Double
    get() = when (this) {
        UnitSystem.METRIC -> 0.5
        UnitSystem.IMPERIAL -> 1.25
    }

/** [milligrams] rounded to the nearest weight this system's plates can make. */
fun roundToPlateIncrement(
    milligrams: Long,
    unitSystem: UnitSystem,
    increment: Double = unitSystem.plateIncrement,
): Long {
    require(increment > 0) { "the increment must be positive, was $increment" }
    val perUnit = unitSystem.milligramsPerUnit
    val steps = (milligrams / perUnit / increment).roundToLong()
    return (steps * increment * perUnit).roundToLong()
}

/** [milligrams] in [unitSystem], as a number with no unit. */
fun formatWeightValue(
    milligrams: Long,
    unitSystem: UnitSystem,
): String = formatNumber(milligrams / unitSystem.milligramsPerUnit, WEIGHT_FRACTION_DIGITS)

/** A projected weight in [unitSystem], as a number with no unit. */
fun formatEstimateValue(
    milligrams: Long,
    unitSystem: UnitSystem,
): String = formatNumber(milligrams / unitSystem.milligramsPerUnit, ESTIMATE_FRACTION_DIGITS)

/** [milligrams] as a projection in [unitSystem], with the unit: `1333 kg`, `2939 lb`. */
fun formatEstimate(
    milligrams: Long,
    unitSystem: UnitSystem,
): String =
    formatMeasure(
        value = milligrams / unitSystem.milligramsPerUnit,
        unit = unitSystem.weightUnit,
        maxFractionDigits = ESTIMATE_FRACTION_DIGITS,
    )

/** A projection in the ambient [LocalUnitSystem], with the unit. */
@Composable
@ReadOnlyComposable
fun formatEstimate(milligrams: Long): String = formatEstimate(milligrams, LocalUnitSystem.current)

/** A projection in the ambient [LocalUnitSystem], without the unit. */
@Composable
@ReadOnlyComposable
fun formatEstimateValue(milligrams: Long): String = formatEstimateValue(milligrams, LocalUnitSystem.current)

/** [milligrams] in [unitSystem], with the unit: `20 kg`, `44.09 lb`, `2,5 kg`. */
fun formatWeight(
    milligrams: Long,
    unitSystem: UnitSystem,
): String =
    formatMeasure(
        value = milligrams / unitSystem.milligramsPerUnit,
        unit = unitSystem.weightUnit,
        maxFractionDigits = WEIGHT_FRACTION_DIGITS,
    )

/** [milligrams] in the ambient [LocalUnitSystem], with the unit. */
@Composable
@ReadOnlyComposable
fun formatWeight(milligrams: Long): String = formatWeight(milligrams, LocalUnitSystem.current)

/** [milligrams] in the ambient [LocalUnitSystem], without the unit. */
@Composable
@ReadOnlyComposable
fun formatWeightValue(milligrams: Long): String = formatWeightValue(milligrams, LocalUnitSystem.current)

/**
 * A user's typed weight back into storage: [text] read as [unitSystem]'s unit, as milligrams, or null when it is not a
 * number.
 */
fun parseWeightMilligrams(
    text: String,
    unitSystem: UnitSystem,
): Long? = parseNumber(text)?.let { weightToMilligrams(it, unitSystem) }

/** [value] of [unitSystem]'s unit as milligrams. */
fun weightToMilligrams(
    value: Double,
    unitSystem: UnitSystem,
): Long = (value * unitSystem.milligramsPerUnit).roundToLong()

/** [text] in the ambient [LocalUnitSystem], as milligrams. */
@Composable
@ReadOnlyComposable
fun parseWeightMilligrams(text: String): Long? = parseWeightMilligrams(text, LocalUnitSystem.current)
