package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/**
 * A record as a row: what kind it is on top, when it was set under it, and what it reads in the accent on the end.
 *
 * @param kind what the record is of, as an eyebrow — `Heaviest`, `Most reps`.
 * @param date when it was set, in the quiet line under the kind.
 * @param contentDescription the whole row as one sentence.
 * @param value the record's own figure — `92 kg` — in the accent.
 * @param name the exercise the record is on, between the kind and the date.
 * @param badge beside the kind, for what marks a row out from its neighbours.
 * @param trailing under the figure, for what qualifies it.
 */
@Composable
fun PersonalRecordRow(
    kind: String,
    date: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    name: String? = null,
    badge: @Composable RowScope.() -> Unit = {},
    trailing: @Composable ColumnScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { this.contentDescription = contentDescription },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow(text = kind)
                badge()
            }
            if (name != null) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = date,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            if (value != null) {
                Text(
                    text = value,
                    style = TitanTheme.typography.numeric,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
            trailing()
        }
    }
}

// Previews

@Preview(name = "Personal record row", widthDp = 360)
@Composable
fun PersonalRecordRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PersonalRecordRowCatalogue()
    }
}

@Preview(name = "Personal record row, dark", widthDp = 360)
@Composable
fun PersonalRecordRowDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        PersonalRecordRowCatalogue()
    }
}

/** The row bare, as a card draws it, and with everything the list hangs off it. */
@Composable
private fun PersonalRecordRowCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        PersonalRecordRow(
            kind = "Heaviest",
            date = "21 Apr",
            contentDescription = "Heaviest, 92 kg, 21 April",
            value = "92 kg",
        )
        PersonalRecordRow(
            kind = "Heaviest",
            date = "21 Apr",
            contentDescription = "Bench press, heaviest, 92 kg, 21 April, new, up 2 kg",
            value = "92 kg",
            name = "Bench press",
            badge = {
                Eyebrow(text = "New", color = MaterialTheme.colorScheme.primary)
            },
            trailing = {
                Text(
                    text = "+2 kg",
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            },
        )
    }
}
