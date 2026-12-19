package com.titan.core.ui.format

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A 20 kg Olympic bar, in milligrams. */
private const val OLYMPIC_BAR = 20_000_000L

/** A working set: 102.5 kg, on the metric plate grid. */
private const val WORKING_SET = 102_500_000L

/** A dumbbell at the smallest fractional plate, to show the display precision. */
private const val MICRO_PLATE = 2_500_000L

/** A session's volume total: 4,820 kg. */
private const val SESSION_VOLUME = 4_820_000_000L

/** An all-time total, to show the grouping hold up past a million. */
private const val CAREER_VOLUME = 1_240_000_000_000L

/** A 5.2 km treadmill run, in centimetres. */
private const val CARDIO_RUN = 520_000L

/** A 400 m repeat — the case that reads as `0.4 km` if the short unit is skipped. */
private const val TRACK_REPEAT = 40_000L

/** A 25 m pool length. */
private const val POOL_LENGTH = 2_500L

/** A marathon, to the metre. */
private const val MARATHON = 4_219_500L

/** A 102 cm chest, in the millimetres the schema stores — `LengthFormatTest`'s own figure. */
private const val CHEST_MM = 1_020

/** A waist that is whole in neither system: 82.3 cm, 32.4 in. */
private const val WAIST_MM = 823

/** A thigh, in millimetres. */
private const val THIGH_MM = 610

/** A wrist — the small end. */
private const val WRIST_MM = 170

/** Weights, volumes, distances and circumferences, all reading the ambient unit system. */
@Composable
fun FormatCatalog(modifier: Modifier = Modifier) {
    CatalogSheet(modifier) {
        FormatSection("Weight") {
            FormatRow("Olympic bar", formatWeight(OLYMPIC_BAR))
            FormatRow("Working set", formatWeight(WORKING_SET))
            FormatRow("Metric micro-plate", formatWeight(MICRO_PLATE))
            FormatRow("Bodyweight set", formatWeight(0))
        }
        FormatSection("Volume") {
            HeroRow(
                value = formatVolumeValue(SESSION_VOLUME),
                unit = LocalUnitSystem.current.weightSuffix,
            )
            FormatRow("This session", formatVolume(SESSION_VOLUME))
            FormatRow("All time", formatVolume(CAREER_VOLUME))
        }
        FormatSection("Distance") {
            FormatRow("Treadmill run", formatDistance(CARDIO_RUN))
            FormatRow("Track repeat", formatDistance(TRACK_REPEAT))
            FormatRow("Pool length", formatDistance(POOL_LENGTH))
            FormatRow("Marathon", formatDistance(MARATHON))
        }
        FormatSection("Circumference") {
            FormatRow("Chest", formatLength(CHEST_MM))
            FormatRow("Waist", formatLength(WAIST_MM))
            FormatRow("Thigh", formatLength(THIGH_MM))
            FormatRow("Wrist", formatLength(WRIST_MM))
        }
        FormatSection("Duration") {
            FormatRow("Rest countdown", 90.seconds.formatAsClock())
            FormatRow("Rest, final seconds", 7.seconds.formatAsClock())
            FormatRow("Session elapsed", (52.minutes + 14.seconds).formatAsElapsed())
            FormatRow("Long session", (2.hours + 3.minutes).formatAsElapsed())
            FormatRow("Template estimate", (53.minutes + 20.seconds).formatAsEstimate())
            FormatRow("Long template estimate", (1.hours + 34.minutes).formatAsEstimate())
        }
    }
}

/** The summary tile: an eyebrow, a figure in the accent, and the unit under it. */
@Composable
private fun HeroRow(
    value: String,
    unit: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = TitanTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Text(
            text = value,
            style = TitanTheme.typography.numericLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Eyebrow(text = unit)
    }
}

/** A labelled value, at the density a settings or summary card uses. */
@Composable
private fun FormatRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun FormatSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        Eyebrow(text = title)
        TitanCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = TitanTheme.spacing.xl)) {
                content()
            }
        }
    }
}

@Composable
private fun CatalogSheet(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
            content = content,
        )
    }
}

@Preview(name = "Formatters - metric - light", widthDp = 360, heightDp = 1000)
@Composable
fun FormatCatalogMetricLightPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, unitSystem = UnitSystem.METRIC) { FormatCatalog() }
}

@Preview(name = "Formatters - metric - dark", widthDp = 360, heightDp = 1000)
@Composable
fun FormatCatalogMetricDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, unitSystem = UnitSystem.METRIC) { FormatCatalog() }
}

@Preview(name = "Formatters - imperial - light", widthDp = 360, heightDp = 1000)
@Composable
fun FormatCatalogImperialLightPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, unitSystem = UnitSystem.IMPERIAL) { FormatCatalog() }
}

@Preview(name = "Formatters - imperial - dark", widthDp = 360, heightDp = 1000)
@Composable
fun FormatCatalogImperialDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, unitSystem = UnitSystem.IMPERIAL) { FormatCatalog() }
}
