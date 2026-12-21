package com.titan.core.ui.format

import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.theme.LocalUnitSystem
import kotlin.math.roundToLong

/** The CLDR unit a climb is quoted in on this system. */
val UnitSystem.elevationUnit: MeasureUnit
    get() = when (this) {
        UnitSystem.METRIC -> MeasureUnit.METER
        UnitSystem.IMPERIAL -> MeasureUnit.FOOT
    }

/** `m` or `ft`, for a field label. */
val UnitSystem.elevationSuffix: String
    get() = unitSymbol(elevationUnit)

/** How many centimetres make one of this system's elevation units; both factors are exact. */
val UnitSystem.centimetresPerElevationUnit: Double
    get() = when (this) {
        UnitSystem.METRIC -> 100.0
        UnitSystem.IMPERIAL -> 30.48
    }

/** [centimetres] in [unitSystem], as a whole number with no unit. */
fun formatElevationValue(
    centimetres: Long,
    unitSystem: UnitSystem,
): String = formatNumber(centimetres / unitSystem.centimetresPerElevationUnit, 0)

/** [centimetres] in [unitSystem], with the unit: `120 m`, `394 ft`. */
fun formatElevation(
    centimetres: Long,
    unitSystem: UnitSystem,
): String =
    formatMeasure(
        value = centimetres / unitSystem.centimetresPerElevationUnit,
        unit = unitSystem.elevationUnit,
        maxFractionDigits = 0,
    )

/** [centimetres] in the ambient [LocalUnitSystem], with the unit. */
@Composable
@ReadOnlyComposable
fun formatElevation(centimetres: Long): String = formatElevation(centimetres, LocalUnitSystem.current)

/**
 * A typed climb back into storage: [text] read as [unitSystem]'s elevation unit, as centimetres, or null when it is not
 * a number.
 */
fun parseElevationCentimetres(
    text: String,
    unitSystem: UnitSystem,
): Long? =
    parseNumber(text)
        ?.roundToFractionDigits(0)
        ?.let { (it * unitSystem.centimetresPerElevationUnit).roundToLong() }
