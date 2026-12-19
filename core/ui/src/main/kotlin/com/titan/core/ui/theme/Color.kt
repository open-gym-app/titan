package com.titan.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Light

private val AccentLight = Color(0xFFCC4226)
private val AccentSoftLight = Color(0xFFF6DFD6)
private val PaperLight = Color(0xFFFAFAF7)
private val CardLight = Color(0xFFFFFFFF)
private val FillLight = Color(0xFFEDEDEA)
private val FillDeepLight = Color(0xFFD8D8D4)
private val InkLight = Color(0xFF1A1A1A)
private val InkSoftLight = Color(0xFF4F4F4C)
private val InkFaintLight = Color(0xFF6E6E6A)
private val RuleLight = Color(0xFFC8C8C8)

internal val TitanLightColorScheme: ColorScheme = lightColorScheme(
    primary = AccentLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = AccentSoftLight,
    onPrimaryContainer = Color(0xFF4A1408),
    inversePrimary = Color(0xFFFF8A5E),

    secondary = Color(0xFF6F5A52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFE5E0),
    onSecondaryContainer = Color(0xFF2A1C16),

    tertiary = Color(0xFF5C5C57),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE6E6E1),
    onTertiaryContainer = Color(0xFF1B1B18),

    background = PaperLight,
    onBackground = InkLight,
    surface = PaperLight,
    onSurface = InkLight,
    surfaceVariant = FillLight,
    onSurfaceVariant = InkSoftLight,
    surfaceTint = AccentLight,

    surfaceContainerLowest = CardLight,
    surfaceContainerLow = CardLight,
    surfaceContainer = FillLight,
    surfaceContainerHigh = Color(0xFFE6E6E2),
    surfaceContainerHighest = FillDeepLight,

    inverseSurface = Color(0xFF2A2A28),
    inverseOnSurface = Color(0xFFF2F2EE),

    error = Color(0xFFA4123A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE1E7),
    onErrorContainer = Color(0xFF3F0417),

    outline = InkFaintLight,
    outlineVariant = RuleLight,
    scrim = Color(0xFF000000),
)

// Dark

private val AccentDark = Color(0xFFFF6B3D)
private val PaperDark = Color(0xFF101014)
private val CardDark = Color(0xFF191920)
private val FillDark = Color(0xFF22222A)
private val FillDeepDark = Color(0xFF2C2C35)
private val InkDark = Color(0xFFECECEA)
private val InkSoftDark = Color(0xFFB4B4B0)
private val InkFaintDark = Color(0xFF8A8A84)
private val RuleDark = Color(0xFF3A3A40)

internal val TitanDarkColorScheme: ColorScheme = darkColorScheme(
    primary = AccentDark,
    onPrimary = Color(0xFF2B0D02),
    primaryContainer = Color(0xFF4A1E0E),
    onPrimaryContainer = Color(0xFFFFD6C4),
    inversePrimary = Color(0xFFB03A1C),

    secondary = Color(0xFFD6BFB5),
    onSecondary = Color(0xFF3A2A22),
    secondaryContainer = Color(0xFF503C33),
    onSecondaryContainer = Color(0xFFF3E1D9),

    tertiary = Color(0xFFC9C9C2),
    onTertiary = Color(0xFF2E2E2A),
    tertiaryContainer = Color(0xFF45453F),
    onTertiaryContainer = Color(0xFFE8E8E1),

    background = PaperDark,
    onBackground = InkDark,
    surface = PaperDark,
    onSurface = InkDark,
    surfaceVariant = FillDark,
    onSurfaceVariant = InkSoftDark,
    surfaceTint = AccentDark,

    surfaceContainerLowest = Color(0xFF0A0A0C),
    surfaceContainerLow = CardDark,
    surfaceContainer = FillDark,
    surfaceContainerHigh = FillDeepDark,
    surfaceContainerHighest = Color(0xFF37373F),

    inverseSurface = InkDark,
    inverseOnSurface = Color(0xFF1A1A1A),

    error = Color(0xFFFF9EB3),
    onError = Color(0xFF4E0018),
    errorContainer = Color(0xFF74102F),
    onErrorContainer = Color(0xFFFFDCE3),

    outline = InkFaintDark,
    outlineVariant = RuleDark,
    scrim = Color(0xFF000000),
)
