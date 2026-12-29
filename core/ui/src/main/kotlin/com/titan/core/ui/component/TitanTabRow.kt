package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme

/**
 * Section tabs: mono labels in a ruled strip, the selected one underlined in the accent.
 *
 * @param labels sentence case; the row uppercases them, as [Eyebrow] does.
 * @param selectedIndex which tab is showing.
 */
@Composable
fun TitanTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = TitanTheme.spacing.md)
                .selectableGroup(),
        ) {
            labels.forEachIndexed { index, label ->
                TabLabel(
                    label = label,
                    selected = index == selectedIndex,
                    onSelect = { onSelect(index) },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** One tab: its label, and the rule under it. */
@Composable
private fun TabLabel(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .selectable(selected = selected, role = Role.Tab, onClick = onSelect)
            .width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Eyebrow(
            text = label,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(
                horizontal = TitanTheme.spacing.lg,
                vertical = TitanTheme.spacing.lg,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(INDICATOR_HEIGHT)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                ),
        )
    }
}

/** Twice the hairline. */
private val INDICATOR_HEIGHT = 2.dp

// Previews

private val PREVIEW_LABELS = listOf("History", "Templates", "Calendar")

@Preview(name = "Tab row", widthDp = 360)
@Composable
fun TitanTabRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TitanTabRow(labels = PREVIEW_LABELS, selectedIndex = 0, onSelect = {})
    }
}

@Preview(name = "Tab row - dark", widthDp = 360)
@Composable
fun TitanTabRowDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TitanTabRow(labels = PREVIEW_LABELS, selectedIndex = 2, onSelect = {})
    }
}
