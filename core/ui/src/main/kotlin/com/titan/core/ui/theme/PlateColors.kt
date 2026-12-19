package com.titan.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The colours a loaded barbell is drawn in, reached through [TitanTheme.plateColors]. */
@Immutable
data class TitanPlateColors(

    /** The tones, heaviest size first. */
    val tones: List<PlateTone>,
) {
    /** The tone for the size at [rank], counting from the heaviest at zero. */
    fun toneFor(rank: Int): PlateTone = tones[rank.coerceIn(0, tones.lastIndex)]
}

/**
 * One step of the ramp: what a plate is filled with, and what its stamped weight is written in.
 *
 * @property fill the plate's face.
 * @property label the weight on it.
 */
@Immutable
data class PlateTone(
    val fill: Color,
    val label: Color,
)

internal val TitanLightPlateColors = TitanPlateColors(
    tones = listOf(
        PlateTone(fill = Color(0xFFCC4226), label = Color(0xFFFFFFFF)),
        PlateTone(fill = Color(0xFF1A1A1A), label = Color(0xFFFAFAF7)),
        PlateTone(fill = Color(0xFF4F4F4C), label = Color(0xFFFAFAF7)),
        PlateTone(fill = Color(0xFF6E6E6A), label = Color(0xFFFAFAF7)),
        PlateTone(fill = Color(0xFF9A9A94), label = Color(0xFF1A1A1A)),
        PlateTone(fill = Color(0xFFC0C0BA), label = Color(0xFF1A1A1A)),
        PlateTone(fill = Color(0xFFE0E0DA), label = Color(0xFF1A1A1A)),
    ),
)

internal val TitanDarkPlateColors = TitanPlateColors(
    tones = listOf(
        PlateTone(fill = Color(0xFFFF6B3D), label = Color(0xFF2B0D02)),
        PlateTone(fill = Color(0xFFECECEA), label = Color(0xFF1A1A1A)),
        PlateTone(fill = Color(0xFFB4B4B0), label = Color(0xFF1A1A1A)),
        PlateTone(fill = Color(0xFF8A8A84), label = Color(0xFF1A1A1A)),
        PlateTone(fill = Color(0xFF5F5F66), label = Color(0xFFECECEA)),
        PlateTone(fill = Color(0xFF43434A), label = Color(0xFFECECEA)),
        PlateTone(fill = Color(0xFF2C2C35), label = Color(0xFFECECEA)),
    ),
)
