package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/** The facts about a thing, two to a row inside one card. */
@Composable
fun MetaGrid(
    entries: List<MetaEntry>,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            entries.chunked(COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                    row.forEach { entry ->
                        MetaCell(entry = entry, modifier = Modifier.weight(1f))
                    }
                    repeat(COLUMNS - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaCell(
    entry: MetaEntry,
    modifier: Modifier = Modifier,
) {
    val spoken = stringResource(R.string.stat_description, entry.label, entry.value)

    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Eyebrow(text = entry.label)
        Text(
            text = entry.value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** How many columns the grid has. */
private const val COLUMNS = 2

// Previews

private val PREVIEW_ENTRIES = listOf(
    MetaEntry(label = "Type", value = "Powerlifting"),
    MetaEntry(label = "Equipment", value = "Barbell"),
    MetaEntry(label = "Mechanic", value = "Compound"),
    MetaEntry(label = "Difficulty", value = "Intermediate"),
    MetaEntry(label = "Tracked", value = "Weight, reps, RPE"),
)

@Preview(name = "Meta grid", widthDp = 360)
@Composable
fun MetaGridPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MetaGridCatalogue()
    }
}

@Preview(name = "Meta grid, dark", widthDp = 360)
@Composable
fun MetaGridDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        MetaGridCatalogue()
    }
}

@Composable
private fun MetaGridCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        MetaGrid(entries = PREVIEW_ENTRIES)
        MetaGrid(entries = PREVIEW_ENTRIES.filter { it.label == "Tracked" })
    }
}
