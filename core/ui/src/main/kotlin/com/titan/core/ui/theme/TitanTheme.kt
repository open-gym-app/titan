package com.titan.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem

/**
 * The app theme: colour, typography, shape, and the token sets Material 3 has no slot for ([TitanSpacing] and
 * [TitanTypography]).
 *
 * @param theme which colour scheme to render in.
 * @param unitSystem the units weights and distances are displayed in; nothing stored is affected.
 * @param reducedMotion whether animations are suppressed, reached from a call site through [LocalReducedMotion].
 */
@Composable
fun TitanTheme(
    theme: ThemePreference = ThemePreference.SYSTEM,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    reducedMotion: Boolean = systemReducedMotion(),
    content: @Composable () -> Unit,
) {
    val dark = theme.isDark()

    CompositionLocalProvider(
        LocalTitanSpacing provides TitanSpacing(),
        LocalTitanTypography provides TitanExtendedTypography,
        LocalTitanPlateColors provides
            if (dark) TitanDarkPlateColors else TitanLightPlateColors,
        LocalTitanCelebrationColors provides
            if (dark) TitanDarkCelebrationColors else TitanLightCelebrationColors,
        LocalTitanQuestColors provides
            if (dark) TitanDarkQuestColors else TitanLightQuestColors,
        LocalTitanMedalColors provides
            if (dark) TitanDarkMedalColors else TitanLightMedalColors,
        LocalTitanSpriteColors provides
            if (dark) TitanDarkSpriteColors else TitanLightSpriteColors,
        LocalReducedMotion provides reducedMotion,
        LocalUnitSystem provides unitSystem,
    ) {
        MaterialTheme(
            colorScheme = if (dark) TitanDarkColorScheme else TitanLightColorScheme,
            typography = TitanMaterialTypography,
            shapes = TitanShapes,
            content = content,
        )
    }
}

/** Whether this preference means "dark", right now. */
@Composable
@ReadOnlyComposable
fun ThemePreference.isDark(): Boolean =
    when (this) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

/** The accessor for the tokens Material's own `MaterialTheme` object does not carry. */
object TitanTheme {

    /** The spacing rhythm. */
    val spacing: TitanSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanSpacing.current

    /** The eyebrow and numeric roles. */
    val typography: TitanTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanTypography.current

    /** The ramp a loaded barbell is drawn in. */
    val plateColors: TitanPlateColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanPlateColors.current

    /** The palette the post-workout payoff is drawn in. */
    val celebration: TitanCelebrationColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanCelebrationColors.current

    /** The grounds a quest's mark is drawn on. */
    val quest: TitanQuestColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanQuestColors.current

    /** The metals an achievement medal is struck in. */
    val medal: TitanMedalColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanMedalColors.current

    /** The titan sprite's colours. */
    val sprite: TitanSpriteColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTitanSpriteColors.current
}

internal val LocalTitanSpacing = staticCompositionLocalOf { TitanSpacing() }
internal val LocalTitanTypography = staticCompositionLocalOf { TitanExtendedTypography }

internal val LocalTitanPlateColors = staticCompositionLocalOf { TitanLightPlateColors }

internal val LocalTitanCelebrationColors = staticCompositionLocalOf { TitanLightCelebrationColors }

internal val LocalTitanQuestColors = staticCompositionLocalOf { TitanLightQuestColors }

internal val LocalTitanMedalColors = staticCompositionLocalOf { TitanLightMedalColors }

internal val LocalTitanSpriteColors = staticCompositionLocalOf { TitanLightSpriteColors }

/** The units every number the user reads is rendered in. */
val LocalUnitSystem = compositionLocalOf { UnitSystem.METRIC }
