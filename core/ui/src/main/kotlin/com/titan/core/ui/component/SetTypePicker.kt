package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * What kind of set this is, picked from the cell that already shows the answer.
 *
 * @param setNumber the set's place in its table, from 1.
 * @param selected the type currently set, which is [SetType.NORMAL] for a set nobody has marked.
 * @param onSelect the type picked.
 * @param isActive whether this is the row being worked.
 * @param enabled false leaves the cell readable and inert.
 */
@Composable
fun SetTypePicker(
    setNumber: Int,
    selected: SetType,
    onSelect: (SetType) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    enabled: Boolean = true,
    extraAction: SetMenuAction? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }
    val spoken = stringResource(R.string.set_type_field, setNumber, selected.label())

    Box(
        modifier = modifier
            .width(INDEX_COLUMN_WIDTH)
            .heightIn(min = PICKER_MIN_HEIGHT)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(
                enabled = enabled,
                role = Role.DropdownList,
                onClick = { expanded = true },
            )
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(MARKER_SIZE)
                .background(
                    color = if (selected == SetType.NORMAL && enabled) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        Color.Transparent
                    },
                    shape = MaterialTheme.shapes.extraSmall,
                ),
            contentAlignment = Alignment.Center,
        ) {
            SetMarker(setNumber = setNumber, setType = selected, isActive = isActive)
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SetType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(text = type.label(), style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        expanded = false
                        onSelect(type)
                    },
                    leadingIcon = {
                        SetTypeChip(setType = type, modifier = Modifier.width(INDEX_COLUMN_WIDTH))
                    },
                    trailingIcon = {
                        if (type == selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
            if (extraAction != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(text = extraAction.label, style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        expanded = false
                        extraAction.onClick()
                    },
                    leadingIcon = { Icon(imageVector = extraAction.icon, contentDescription = null) },
                )
            }
        }
    }
}

/** One more thing a set's menu offers beyond its type. */
@Immutable
data class SetMenuAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/** How tall the tappable cell is. */
private val PICKER_MIN_HEIGHT: Dp = 40.dp

// Previews

@Preview(name = "Set type picker", widthDp = 360)
@Composable
fun SetTypePickerPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SetTypePickerCatalogue()
    }
}

@Preview(name = "Set type picker, dark", widthDp = 360)
@Composable
fun SetTypePickerDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        SetTypePickerCatalogue()
    }
}

/** All five types as a row's leading cell draws them, each beside the word it stands for. */
@Composable
private fun SetTypePickerCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        SetType.entries.forEachIndexed { index, type ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SetTypePicker(setNumber = index + 1, selected = type, onSelect = {})
                Text(
                    text = type.label(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
