package com.titan.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** WCAG AA, asserted. */
class ColorSchemeContrastTest {

    private data class ContrastPair(
        val foreground: String,
        val background: String,
        val minimum: Double,
    )

    private val textPairs = listOf(
        ContrastPair("onPrimary", "primary", TEXT),
        ContrastPair("onPrimaryContainer", "primaryContainer", TEXT),
        ContrastPair("onSecondary", "secondary", TEXT),
        ContrastPair("onSecondaryContainer", "secondaryContainer", TEXT),
        ContrastPair("onTertiary", "tertiary", TEXT),
        ContrastPair("onTertiaryContainer", "tertiaryContainer", TEXT),
        ContrastPair("onError", "error", TEXT),
        ContrastPair("onErrorContainer", "errorContainer", TEXT),
        ContrastPair("onBackground", "background", TEXT),
        ContrastPair("onSurface", "surface", TEXT),
        ContrastPair("onSurfaceVariant", "surface", TEXT),
        ContrastPair("onSurfaceVariant", "surfaceVariant", TEXT),
        ContrastPair("inverseOnSurface", "inverseSurface", TEXT),
        ContrastPair("onSurface", "surfaceContainerLow", TEXT),
        ContrastPair("onSurface", "surfaceContainer", TEXT),
        ContrastPair("onSurface", "surfaceContainerHigh", TEXT),
        ContrastPair("onSurface", "surfaceContainerHighest", TEXT),
        ContrastPair("onSurfaceVariant", "surfaceContainerLow", TEXT),
        ContrastPair("onSurfaceVariant", "surfaceContainer", TEXT),
        ContrastPair("onSurfaceVariant", "surfaceContainerHigh", TEXT),
        ContrastPair("onSurfaceVariant", "surfaceContainerHighest", TEXT),
        ContrastPair("primary", "surface", TEXT),
        ContrastPair("primary", "background", TEXT),
        ContrastPair("primary", "surfaceContainerLow", TEXT),
        ContrastPair("error", "surface", TEXT),
        ContrastPair("onSurfaceVariant", "background", TEXT),
        ContrastPair("onBackground", "surfaceContainerHigh", TEXT),
    )

    private val boundaryPairs = listOf(
        ContrastPair("outline", "surface", CONTROL),
        ContrastPair("outline", "surfaceContainerLow", CONTROL),
        ContrastPair("outline", "surfaceContainer", CONTROL),
        ContrastPair("primary", "surfaceContainer", CONTROL),
        ContrastPair("primary", "surfaceContainerHighest", CONTROL),
    )

    @Test
    fun `light scheme text meets WCAG AA`() {
        assertMeetsMinimum("light", TitanLightColorScheme, textPairs)
    }

    @Test
    fun `dark scheme text meets WCAG AA`() {
        assertMeetsMinimum("dark", TitanDarkColorScheme, textPairs)
    }

    @Test
    fun `light scheme control boundaries meet WCAG AA`() {
        assertMeetsMinimum("light", TitanLightColorScheme, boundaryPairs)
    }

    @Test
    fun `dark scheme control boundaries meet WCAG AA`() {
        assertMeetsMinimum("dark", TitanDarkColorScheme, boundaryPairs)
    }

    @Test
    fun `a plate's stamped weight reads on the plate, in both schemes`() {
        listOf("light" to TitanLightPlateColors, "dark" to TitanDarkPlateColors)
            .forEach { (name, plates) ->
                val failures = plates.tones.mapIndexedNotNull { rank, tone ->
                    val ratio = contrast(tone.label, tone.fill)
                    "plate tone %d = %.2f:1 (needs %.1f:1)".format(rank, ratio, TEXT)
                        .takeIf { ratio < TEXT }
                }
                assertTrue("$name ramp fails WCAG AA:\n" + failures.joinToString("\n"), failures.isEmpty())
            }
    }

    @Test
    fun `a plate is distinguishable from the plate above it in the ramp`() {
        listOf(TitanLightPlateColors, TitanDarkPlateColors).forEach { plates ->
            plates.tones.zipWithNext().forEachIndexed { rank, (heavier, lighter) ->
                val ratio = contrast(heavier.fill, lighter.fill)
                assertTrue("tones $rank and ${rank + 1} are $ratio:1 apart", ratio >= ADJACENT_PLATES)
            }
        }
    }

    @Test
    fun `the celebration's tones carry their own labels, in both schemes`() {
        listOf(
            Triple("light", TitanLightCelebrationColors, TitanLightColorScheme),
            Triple("dark", TitanDarkCelebrationColors, TitanDarkColorScheme),
        ).forEach { (name, celebration, scheme) ->
            val pairs = listOf(
                Triple("onXp on xp", contrast(celebration.onXp, celebration.xp), TEXT),
                Triple("onLevelUp on levelUp", contrast(celebration.onLevelUp, celebration.levelUp), TEXT),
                Triple("onLevelUp on levelUpEdge", contrast(celebration.onLevelUp, celebration.levelUpEdge), TEXT),
                Triple(
                    "onAchievement on achievement",
                    contrast(celebration.onAchievement, celebration.achievement),
                    TEXT,
                ),
                Triple("xp on the card", contrast(celebration.xp, scheme.surfaceContainerLow), TEXT),
                Triple("xp against xpTrack", contrast(celebration.xp, celebration.xpTrack), CONTROL),
            )
            val failures = pairs.mapNotNull { (label, ratio, minimum) ->
                "%s = %.2f:1 (needs %.1f:1)".format(label, ratio, minimum).takeIf { ratio < minimum }
            }
            assertTrue(
                "$name celebration fails WCAG AA:\n" + failures.joinToString("\n"),
                failures.isEmpty(),
            )
        }
    }

    @Test
    fun `a quest mark's glyph reads on its own ground, in both schemes`() {
        listOf(
            Triple("light", TitanLightQuestColors, TitanLightColorScheme),
            Triple("dark", TitanDarkQuestColors, TitanDarkColorScheme),
        ).forEach { (name, quest, scheme) ->
            val pairs = listOf(
                Triple("onSessions on sessions", contrast(quest.onSessions, quest.sessions), CONTROL),
                Triple("onRecords on records", contrast(quest.onRecords, quest.records), CONTROL),
                Triple("onVolume on volume", contrast(quest.onVolume, quest.volume), CONTROL),
                Triple("sessions on the card", contrast(quest.sessions, scheme.surfaceContainerLow), MARK),
                Triple("records on the card", contrast(quest.records, scheme.surfaceContainerLow), MARK),
                Triple("volume on the card", contrast(quest.volume, scheme.surfaceContainerLow), MARK),
            )
            val failures = pairs.mapNotNull { (label, ratio, minimum) ->
                "%s = %.2f:1 (needs %.1f:1)".format(label, ratio, minimum).takeIf { ratio < minimum }
            }
            assertTrue(
                "$name quest marks fail:\n" + failures.joinToString("\n"),
                failures.isEmpty(),
            )
        }
    }

    @Test
    fun `a medal's glyph reads on its own metal, in both schemes`() {
        listOf(
            Triple("light", TitanLightMedalColors, TitanLightColorScheme),
            Triple("dark", TitanDarkMedalColors, TitanDarkColorScheme),
        ).forEach { (name, medal, scheme) ->
            val pairs = listOf(
                Triple("goldGlyph on goldFace", contrast(medal.goldGlyph, medal.goldFace), CONTROL),
                Triple("silverGlyph on silverFace", contrast(medal.silverGlyph, medal.silverFace), CONTROL),
                Triple("bronzeGlyph on bronzeFace", contrast(medal.bronzeGlyph, medal.bronzeFace), CONTROL),
                Triple("lockedGlyph on lockedFace", contrast(medal.lockedGlyph, medal.lockedFace), CONTROL),
                Triple("goldRim against goldFace", contrast(medal.goldRim, medal.goldFace), MARK),
                Triple("silverRim against silverFace", contrast(medal.silverRim, medal.silverFace), MARK),
                Triple("bronzeRim against bronzeFace", contrast(medal.bronzeRim, medal.bronzeFace), MARK),
                Triple("lockedRim against lockedFace", contrast(medal.lockedRim, medal.lockedFace), MARK),
                Triple("gold on the card", contrast(medal.goldFace, scheme.surfaceContainerLow), MARK),
                Triple("silver on the card", contrast(medal.silverFace, scheme.surfaceContainerLow), MARK),
                Triple("bronze on the card", contrast(medal.bronzeFace, scheme.surfaceContainerLow), MARK),
                Triple("locked on the card", contrast(medal.lockedFace, scheme.surfaceContainerLow), MARK),
            )
            val failures = pairs.mapNotNull { (label, ratio, minimum) ->
                "%s = %.2f:1 (needs %.1f:1)".format(label, ratio, minimum).takeIf { ratio < minimum }
            }
            assertTrue(
                "$name medals fail:\n" + failures.joinToString("\n"),
                failures.isEmpty(),
            )
        }
    }

    @Test
    fun `negative - the checker rejects a pair that does not meet AA`() {
        assertTrue(contrast(Color(0xFF8A8A8A), Color(0xFFFFFFFF)) < TEXT)
    }

    private fun assertMeetsMinimum(
        name: String,
        scheme: ColorScheme,
        pairs: List<ContrastPair>,
    ) {
        val failures = pairs.mapNotNull { pair ->
            val ratio = contrast(scheme.slot(pair.foreground), scheme.slot(pair.background))
            "%s on %s = %.2f:1 (needs %.1f:1)".format(pair.foreground, pair.background, ratio, pair.minimum)
                .takeIf { ratio < pair.minimum }
        }
        assertTrue("$name scheme fails WCAG AA:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    /** A colour slot and its name, for the failure message. */
    @Suppress("CyclomaticComplexMethod")
    private fun ColorScheme.slot(name: String): Color =
        when (name) {
            "primary" -> primary
            "onPrimary" -> onPrimary
            "primaryContainer" -> primaryContainer
            "onPrimaryContainer" -> onPrimaryContainer
            "secondary" -> secondary
            "onSecondary" -> onSecondary
            "secondaryContainer" -> secondaryContainer
            "onSecondaryContainer" -> onSecondaryContainer
            "tertiary" -> tertiary
            "onTertiary" -> onTertiary
            "tertiaryContainer" -> tertiaryContainer
            "onTertiaryContainer" -> onTertiaryContainer
            "error" -> error
            "onError" -> onError
            "errorContainer" -> errorContainer
            "onErrorContainer" -> onErrorContainer
            "background" -> background
            "onBackground" -> onBackground
            "surface" -> surface
            "onSurface" -> onSurface
            "surfaceVariant" -> surfaceVariant
            "onSurfaceVariant" -> onSurfaceVariant
            "surfaceContainerLow" -> surfaceContainerLow
            "surfaceContainer" -> surfaceContainer
            "surfaceContainerHigh" -> surfaceContainerHigh
            "surfaceContainerHighest" -> surfaceContainerHighest
            "inverseSurface" -> inverseSurface
            "inverseOnSurface" -> inverseOnSurface
            "outline" -> outline
            else -> throw IllegalArgumentException("Unknown colour slot '$name'")
        }

    private companion object {
        /** WCAG 2.1 §1.4.3, normal-size text. */
        const val TEXT = 4.5

        /** WCAG 2.1 §1.4.11, the boundary of a user-interface component. */
        const val CONTROL = 3.0

        /** Not a WCAG figure: two big filled shapes next to each other, told apart. */
        const val ADJACENT_PLATES = 1.3

        /** Not a WCAG figure either: a tinted mark, told apart from the card behind it. */
        const val MARK = 1.15

        fun contrast(
            a: Color,
            b: Color,
        ): Double {
            val (lighter, darker) = listOf(luminance(a), luminance(b)).sortedDescending()
            return (lighter + 0.05) / (darker + 0.05)
        }

        /** WCAG 2.1 relative luminance. */
        fun luminance(color: Color): Double =
            0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
    }
}
