package com.titan.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The colours the post-workout payoff is drawn in, reached through [TitanTheme.celebration].
 *
 * @property xp the accent the XP figure and its progress bar are drawn in.
 * @property onXp what reads on [xp] when it is used as a fill.
 * @property xpTrack the unfilled remainder of the level bar.
 * @property levelUp the crossing's own tone, used as the level-up banner's ground.
 * @property onLevelUp what reads on [levelUp].
 * @property levelUpEdge the banner's far gradient stop, which the ground melts into.
 * @property achievement the ground an unlocked-milestone chip sits on.
 * @property onAchievement what reads on [achievement].
 * @property confetti the flourish's palette, in the order pieces are cycled through it.
 */
@Immutable
data class TitanCelebrationColors(
    val xp: Color,
    val onXp: Color,
    val xpTrack: Color,
    val levelUp: Color,
    val onLevelUp: Color,
    val levelUpEdge: Color,
    val achievement: Color,
    val onAchievement: Color,
    val confetti: List<Color>,
)

internal val TitanLightCelebrationColors = TitanCelebrationColors(
    xp = Color(0xFFCC4226),
    onXp = Color(0xFFFFFFFF),
    xpTrack = Color(0xFFEDEDEA),
    levelUp = Color(0xFF4B2A7B),
    onLevelUp = Color(0xFFFFFFFF),
    levelUpEdge = Color(0xFF9A3B6B),
    achievement = Color(0xFFF6DFD6),
    onAchievement = Color(0xFF4A1408),
    confetti = listOf(
        Color(0xFFCC4226),
        Color(0xFF4B2A7B),
        Color(0xFF1F7A63),
        Color(0xFFD99A16),
        Color(0xFF9A3B6B),
    ),
)

internal val TitanDarkCelebrationColors = TitanCelebrationColors(
    xp = Color(0xFFFF6B3D),
    onXp = Color(0xFF2B0D02),
    xpTrack = Color(0xFF22222A),
    levelUp = Color(0xFF6B44A8),
    onLevelUp = Color(0xFFFFFFFF),
    levelUpEdge = Color(0xFFBC4581),
    achievement = Color(0xFF4A1E0E),
    onAchievement = Color(0xFFFFD9C7),
    confetti = listOf(
        Color(0xFFFF6B3D),
        Color(0xFF9A7BE0),
        Color(0xFF3FBF9F),
        Color(0xFFF2C14E),
        Color(0xFFE87BAE),
    ),
)
