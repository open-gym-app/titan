package com.titan.core.ui.format

import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.titan.core.domain.model.MILLIMETRES_PER_CENTIMETRE
import com.titan.core.domain.model.MILLIMETRES_PER_INCH
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.theme.LocalUnitSystem
import kotlin.math.roundToInt

/** How many decimals a circumference is shown to. */
private const val LENGTH_FRACTION_DIGITS = 1

/** The CLDR unit a tape is marked in on this system. */
val UnitSystem.lengthUnit: MeasureUnit
    get() = when (this) {
        UnitSystem.METRIC -> MeasureUnit.CENTIMETER
        UnitSystem.IMPERIAL -> MeasureUnit.INCH
    }

/** `cm` or `in`, for a label that shows the unit without a number in front of it — `po` to a French reader, `pol.`. */
val UnitSystem.lengthSuffix: String
    get() = unitSymbol(lengthUnit)

/** How many millimetres make one of this system's tape units. */
val UnitSystem.millimetresPerLengthUnit: Double
    get() = when (this) {
        UnitSystem.METRIC -> MILLIMETRES_PER_CENTIMETRE
        UnitSystem.IMPERIAL -> MILLIMETRES_PER_INCH
    }

/** [millimetres] in [unitSystem], as a number with no unit. */
fun formatLengthValue(
    millimetres: Int,
    unitSystem: UnitSystem,
): String = formatNumber(millimetres / unitSystem.millimetresPerLengthUnit, LENGTH_FRACTION_DIGITS)

/** [millimetres] in [unitSystem], with the unit: `102 cm`, `40.2 in`. */
fun formatLength(
    millimetres: Int,
    unitSystem: UnitSystem,
): String =
    formatMeasure(
        value = millimetres / unitSystem.millimetresPerLengthUnit,
        unit = unitSystem.lengthUnit,
        maxFractionDigits = LENGTH_FRACTION_DIGITS,
    )

/** [millimetres] in the ambient [LocalUnitSystem], with the unit. */
@Composable
@ReadOnlyComposable
fun formatLength(millimetres: Int): String = formatLength(millimetres, LocalUnitSystem.current)

/** [millimetres] in the ambient [LocalUnitSystem], without the unit. */
@Composable
@ReadOnlyComposable
fun formatLengthValue(millimetres: Int): String = formatLengthValue(millimetres, LocalUnitSystem.current)

/**
 * A user's typed circumference back into storage: [text] read as [unitSystem]'s tape unit, as millimetres, or null when
 * it is not a number.
 */
fun parseLengthMillimetres(
    text: String,
    unitSystem: UnitSystem,
): Int? = parseNumber(text)?.let { lengthToMillimetres(it, unitSystem) }

/** [value] of [unitSystem]'s tape unit as millimetres. */
fun lengthToMillimetres(
    value: Double,
    unitSystem: UnitSystem,
): Int = (value * unitSystem.millimetresPerLengthUnit).roundToInt()

/** [text] in the ambient [LocalUnitSystem], as millimetres. */
@Composable
@ReadOnlyComposable
fun parseLengthMillimetres(text: String): Int? = parseLengthMillimetres(text, LocalUnitSystem.current)
