package com.titan.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Fuel's two colours: the container its icon, chip and food tiles sit on, and the content drawn
 * on it.
 *
 * Fuel **reuses a quest family** rather than adding a hue of its own: the records' amber. The
 * accent stays reserved for the titan's feet, its sparks and a hungry titan.
 */
data class TitanFuelColors(
    val container: Color,
    val content: Color,
)

/** Fuel's colours in the current theme. */
val TitanTheme.fuel: TitanFuelColors
    @Composable
    @ReadOnlyComposable
    get() = TitanFuelColors(quest.records, quest.onRecords)
