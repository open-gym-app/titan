package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.ui.R
import com.titan.core.ui.format.formatRpe
import com.titan.core.ui.theme.TitanTheme

/**
 * How hard the set was, picked from the cell that shows it.
 *
 * @param setNumber the set being rated, from 1.
 * @param rpe the stored value (RPE × 10), or null when the set has not been rated.
 * @param onRpeChange the new stored value, or null from the menu's own "not rated" item.
 * @param enabled false leaves the value readable and the menu shut.
 */
@Composable
fun RpePicker(
    setNumber: Int,
    rpe: Int?,
    onRpeChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }
    val spoken = if (rpe != null) {
        stringResource(R.string.set_log_rpe_value, setNumber, formatRpe(rpe))
    } else {
        stringResource(R.string.set_log_rpe_none, setNumber)
    }

    Box(
        modifier = modifier
            .width(RPE_COLUMN_WIDTH)
            .heightIn(min = PICKER_MIN_HEIGHT)
            .background(
                color = if (enabled) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                shape = MaterialTheme.shapes.extraSmall,
            )
            .clickable(
                enabled = enabled,
                role = Role.DropdownList,
                onClick = { expanded = true },
            )
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = rpe?.let(::formatRpe) ?: stringResource(R.string.set_log_rpe_unset),
            style = TitanTheme.typography.numericSmall,
            color = if (rpe == null) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
        )

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Text(
                text = stringResource(R.string.rpe_scale_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .width(MENU_WIDTH)
                    .padding(
                        horizontal = TitanTheme.spacing.xxl,
                        vertical = TitanTheme.spacing.md,
                    ),
            )
            HorizontalDivider()

            RPE_SCALE.forEach { value ->
                RpeMenuItem(
                    label = formatRpe(value),
                    spoken = stringResource(R.string.rpe_value, formatRpe(value)),
                    selected = value == rpe,
                    onClick = {
                        expanded = false
                        onRpeChange(value)
                    },
                )
            }

            HorizontalDivider()
            RpeMenuItem(
                label = stringResource(R.string.rpe_not_rated),
                spoken = stringResource(R.string.rpe_not_rated),
                selected = rpe == null,
                onClick = {
                    expanded = false
                    onRpeChange(null)
                },
            )
        }
    }
}

/** One rating in the menu: the figure, and a tick on the one the set already carries. */
@Composable
private fun RpeMenuItem(
    label: String,
    spoken: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = TitanTheme.typography.numeric,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        onClick = onClick,
        modifier = Modifier
            .width(MENU_WIDTH)
            .semantics { contentDescription = spoken },
        trailingIcon = {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
    )
}

/** The scale offered, as stored values: 6.0 to 10.0 in halves. */
private val RPE_SCALE = listOf(60, 65, 70, 75, 80, 85, 90, 95, WorkoutSet.RPE_MAX)

/** How wide the menu is. */
private val MENU_WIDTH: Dp = 220.dp

/** The picker's minimum height. */
private val PICKER_MIN_HEIGHT: Dp = 40.dp

// Previews

@Preview(name = "RPE picker", widthDp = 360)
@Composable
fun RpePickerPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        RpePickerCatalogue()
    }
}

@Preview(name = "RPE picker, dark", widthDp = 360)
@Composable
fun RpePickerDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        RpePickerCatalogue()
    }
}

/** Rated, unrated, and read-only, as the three states a row's rating cell is drawn in. */
@Composable
private fun RpePickerCatalogue() {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        RpePicker(setNumber = 1, rpe = 85, onRpeChange = {})
        RpePicker(setNumber = 2, rpe = null, onRpeChange = {})
        RpePicker(setNumber = 3, rpe = 100, onRpeChange = {}, enabled = false)
    }
}
