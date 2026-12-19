package com.titan.core.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.milligramsPerUnit
import com.titan.core.ui.theme.LocalUnitSystem

/** How many decimals a volume total is shown to. */
private const val VOLUME_FRACTION_DIGITS = 0

/**
 * [milligrams] of volume in [unitSystem], grouped, with no unit — for the stat tile that draws `VOLUME`, the figure and
 * `kg` as three separate type roles.
 */
fun formatVolumeValue(
    milligrams: Long,
    unitSystem: UnitSystem,
): String =
    formatNumber(
        value = milligrams / unitSystem.milligramsPerUnit,
        maxFractionDigits = VOLUME_FRACTION_DIGITS,
        grouping = true,
    )

/** [milligrams] of volume in [unitSystem], with the unit: `4,820 kg`, `10,626 lb`. */
fun formatVolume(
    milligrams: Long,
    unitSystem: UnitSystem,
): String =
    formatMeasure(
        value = milligrams / unitSystem.milligramsPerUnit,
        unit = unitSystem.weightUnit,
        maxFractionDigits = VOLUME_FRACTION_DIGITS,
        grouping = true,
    )

/** [milligrams] of volume in the ambient [LocalUnitSystem], with the unit. */
@Composable
@ReadOnlyComposable
fun formatVolume(milligrams: Long): String = formatVolume(milligrams, LocalUnitSystem.current)

/** [milligrams] of volume in the ambient [LocalUnitSystem], without the unit. */
@Composable
@ReadOnlyComposable
fun formatVolumeValue(milligrams: Long): String = formatVolumeValue(milligrams, LocalUnitSystem.current)
