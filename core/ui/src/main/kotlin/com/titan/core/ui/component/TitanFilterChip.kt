package com.titan.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.PillShape
import com.titan.core.ui.theme.TitanTheme

/**
 * A filter, as a capsule that is either on or off.
 *
 * @param label the text.
 * @param multiple whether this chip is one of several that can be on at once.
 * @param enabled false makes the chip inert without changing what it shows, the way [SetLogRow]'s fields go read-only:
 *   the row is still saying which option is chosen, and a greyed-out answer is harder to read than a live one.
 */
@Composable
fun TitanFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    multiple: Boolean = false,
    enabled: Boolean = true,
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .selectable(
                selected = selected,
                enabled = enabled,
                role = if (multiple) Role.Checkbox else Role.RadioButton,
                onClick = onClick,
            ),
        shape = PillShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = HAIRLINE_WIDTH,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Text(
            text = label.uppercase(LocalLocale.current.platformLocale),
            style = TitanTheme.typography.eyebrow,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = TitanTheme.spacing.lg,
                vertical = TitanTheme.spacing.md,
            ),
        )
    }
}

/** A scrolling row of them, bleeding to the screen edge. */
@Composable
fun TitanFilterChipRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = TitanTheme.spacing.screen),
    content: LazyListScope.() -> Unit,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        content = content,
    )
}

// Previews

@Preview(name = "Filter chips", widthDp = 360)
@Composable
fun TitanFilterChipPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        FilterChipCatalogue()
    }
}

@Preview(name = "Filter chips, dark", widthDp = 360)
@Composable
fun TitanFilterChipDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        FilterChipCatalogue()
    }
}

@Composable
private fun FilterChipCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        TitanFilterChipRow {
            items(listOf("All", "Chest", "Back", "Quads", "Shoulders", "Biceps")) { label ->
                TitanFilterChip(label = label, selected = label == "All", onClick = {})
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
            modifier = Modifier.padding(horizontal = TitanTheme.spacing.screen),
        ) {
            TitanFilterChip(label = "Barbell", selected = true, onClick = {}, multiple = true)
            TitanFilterChip(label = "Dumbbell", selected = false, onClick = {}, multiple = true)
            TitanFilterChip(label = "Cable", selected = false, onClick = {}, multiple = true)
        }
    }
}
