package com.titan.core.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.theme.LocalUnitSystem
import kotlin.math.roundToLong

/** [centimetres] in [unitSystem], as a number with no unit. */
fun formatDistanceValue(
    centimetres: Long,
    unitSystem: UnitSystem,
): String = formatDistanceValue(centimetres, unitSystem.distanceUnitFor(centimetres))

/** [centimetres] in an explicitly chosen [unit], as a number with no unit. */
fun formatDistanceValue(
    centimetres: Long,
    unit: DistanceUnit,
): String = formatNumber(centimetres / unit.centimetres, unit.fractionDigits)

/** The unit [centimetres] would be shown in on this system: `m`, `km`, `yd` or `mi`. */
fun distanceSuffix(
    centimetres: Long,
    unitSystem: UnitSystem,
): String = unitSystem.distanceUnitFor(centimetres).suffix

/** [centimetres] in [unitSystem], with the unit: `400 m`, `5.2 km`, `437 yd`, `3.23 mi`. */
fun formatDistance(
    centimetres: Long,
    unitSystem: UnitSystem,
): String = formatDistance(centimetres, unitSystem.distanceUnitFor(centimetres))

/** [centimetres] in an explicitly chosen [unit], with the unit. */
fun formatDistance(
    centimetres: Long,
    unit: DistanceUnit,
): String =
    formatMeasure(
        value = centimetres / unit.centimetres,
        unit = unit.measureUnit,
        maxFractionDigits = unit.fractionDigits,
    )

/** [centimetres] in the ambient [LocalUnitSystem], with the unit. */
@Composable
@ReadOnlyComposable
fun formatDistance(centimetres: Long): String = formatDistance(centimetres, LocalUnitSystem.current)

/** [centimetres] in the ambient [LocalUnitSystem], without the unit. */
@Composable
@ReadOnlyComposable
fun formatDistanceValue(centimetres: Long): String = formatDistanceValue(centimetres, LocalUnitSystem.current)

/**
 * A stored distance as it is put back into a field typed in [unit]: a number with no unit, to
 * [DistanceUnit.entryFractionDigits].
 */
fun formatDistanceEntry(
    centimetres: Long,
    unit: DistanceUnit,
): String = formatNumber(centimetres / unit.centimetres, unit.entryFractionDigits)

/** A user's typed distance back into storage: [text] read as [unit], as centimetres, or null when it is not a number. */
fun parseDistanceCentimetres(
    text: String,
    unit: DistanceUnit,
): Long? =
    parseNumber(text)
        ?.roundToFractionDigits(unit.entryFractionDigits)
        ?.let { (it * unit.centimetres).roundToLong() }
