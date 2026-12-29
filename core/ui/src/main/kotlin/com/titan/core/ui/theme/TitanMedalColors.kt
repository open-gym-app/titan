package com.titan.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The metals an achievement medal is struck in, reached through [TitanTheme.medal].
 *
 * @property goldFace the lit facets of the top rung of a ladder.
 * @property goldEdge its shaded facets.
 * @property goldRim the ring bounding the disc, and the deepest of the three.
 * @property goldGlyph the mark struck into the middle.
 * @property silverFace the lit facets of a middle rung.
 * @property silverEdge its shaded facets.
 * @property silverRim its ring.
 * @property silverGlyph the mark struck into it.
 * @property bronzeFace the lit facets of a first rung.
 * @property bronzeEdge its shaded facets.
 * @property bronzeRim its ring.
 * @property bronzeGlyph the mark struck into it.
 * @property lockedFace the ground of a milestone not yet held.
 * @property lockedEdge its shaded facets — a narrower gap than the metals'.
 * @property lockedRim its ring.
 * @property lockedGlyph the padlock.
 * @property ribbon the band a held medal hangs from.
 * @property ribbonShade the far side of the fold.
 * @property shine the sweep that crosses a medal as it is struck.
 */
@Immutable
data class TitanMedalColors(
    val goldFace: Color,
    val goldEdge: Color,
    val goldRim: Color,
    val goldGlyph: Color,
    val silverFace: Color,
    val silverEdge: Color,
    val silverRim: Color,
    val silverGlyph: Color,
    val bronzeFace: Color,
    val bronzeEdge: Color,
    val bronzeRim: Color,
    val bronzeGlyph: Color,
    val lockedFace: Color,
    val lockedEdge: Color,
    val lockedRim: Color,
    val lockedGlyph: Color,
    val ribbon: Color,
    val ribbonShade: Color,
    val shine: Color,
)

internal val TitanLightMedalColors = TitanMedalColors(
    goldFace = Color(0xFFE8B33D),
    goldEdge = Color(0xFFC9901D),
    goldRim = Color(0xFF8A6209),
    goldGlyph = Color(0xFF3D2A02),
    silverFace = Color(0xFFC9CDD2),
    silverEdge = Color(0xFFA5ABB2),
    silverRim = Color(0xFF767C83),
    silverGlyph = Color(0xFF24282C),
    bronzeFace = Color(0xFFD08A55),
    bronzeEdge = Color(0xFFAE6A38),
    bronzeRim = Color(0xFF7E4A22),
    bronzeGlyph = Color(0xFF33190A),
    lockedFace = Color(0xFFDCDCD6),
    lockedEdge = Color(0xFFD0D0CA),
    lockedRim = Color(0xFFA9A9A3),
    lockedGlyph = Color(0xFF6B6B66),
    ribbon = Color(0xFF4B2A7B),
    ribbonShade = Color(0xFF34195C),
    shine = Color(0xCCFFFFFF),
)

internal val TitanDarkMedalColors = TitanMedalColors(
    goldFace = Color(0xFFD9A431),
    goldEdge = Color(0xFFB07F14),
    goldRim = Color(0xFF6E4F06),
    goldGlyph = Color(0xFF2A1C01),
    silverFace = Color(0xFFB6BCC2),
    silverEdge = Color(0xFF8E949B),
    silverRim = Color(0xFF5E646B),
    silverGlyph = Color(0xFF1B1E21),
    bronzeFace = Color(0xFFC17E48),
    bronzeEdge = Color(0xFF9A5F2F),
    bronzeRim = Color(0xFF66391A),
    bronzeGlyph = Color(0xFF2B1408),
    lockedFace = Color(0xFF2E2E36),
    lockedEdge = Color(0xFF26262D),
    lockedRim = Color(0xFF3E3E48),
    lockedGlyph = Color(0xFF9A9AA4),
    ribbon = Color(0xFF6B44A8),
    ribbonShade = Color(0xFF4A2C7A),
    shine = Color(0xB3FFFFFF),
)
