package com.titan.feature.history.library.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.library.ExerciseLibraryUiState

/** The tab's header: what the library holds, and the way to add to it. */
@Composable
internal fun LibraryHeader(
    state: ExerciseLibraryUiState,
    searchExpanded: Boolean,
    onToggleSearch: () -> Unit,
    onOpenFilters: () -> Unit,
    onNewExercise: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = TitanTheme.spacing.screen, end = TitanTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Eyebrow(text = state.subtitle(selecting = false))
            LibraryActions(
                searchExpanded = searchExpanded,
                hasChipFilters = state.hasChipFilters,
                onToggleSearch = onToggleSearch,
                onOpenFilters = onOpenFilters,
                onNewExercise = onNewExercise,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * Search, filters, and adding to the library.
 *
 * @param compact the bar has a navigation icon and a title to fit as well, so `+ NEW` is drawn as a `+`.
 */
@Composable
private fun LibraryActions(
    searchExpanded: Boolean,
    hasChipFilters: Boolean,
    onToggleSearch: () -> Unit,
    onOpenFilters: () -> Unit,
    onNewExercise: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggleSearch) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.library_search),
                tint = if (searchExpanded) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        IconButton(onClick = onOpenFilters) {
            Icon(
                imageVector = if (hasChipFilters) {
                    Icons.Filled.FilterAlt
                } else {
                    Icons.Outlined.FilterAlt
                },
                contentDescription = stringResource(R.string.library_filters),
                tint = if (hasChipFilters) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (compact) {
            IconButton(onClick = onNewExercise) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.library_new_description),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            TextButton(onClick = onNewExercise) {
                Eyebrow(
                    text = stringResource(R.string.library_new),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * The picker's bar: the way back, what it is for, how much is picked, and `+ NEW`.
 *
 * @param replacing whether the picker is filling one slot.
 * @param onBack the way out — nullable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickerTopBar(
    state: ExerciseLibraryUiState,
    replacing: Boolean,
    searchExpanded: Boolean,
    onBack: (() -> Unit)?,
    onToggleSearch: () -> Unit,
    onOpenFilters: () -> Unit,
    onNewExercise: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        TopAppBar(
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.library_back),
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = stringResource(
                            if (replacing) {
                                R.string.library_title_replace
                            } else {
                                R.string.library_title_select
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Eyebrow(text = state.subtitle(selecting = true))
                }
            },
            actions = {
                LibraryActions(
                    searchExpanded = searchExpanded,
                    hasChipFilters = state.hasChipFilters,
                    onToggleSearch = onToggleSearch,
                    onOpenFilters = onOpenFilters,
                    onNewExercise = onNewExercise,
                    compact = true,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** `873 EXERCISES`, `12 OF 873`, or `3 SELECTED` — the count, in whichever bar is drawn. */
@Composable
private fun ExerciseLibraryUiState.subtitle(selecting: Boolean): String =
    when {
        selecting -> pluralStringResource(R.plurals.library_selected, selection.size, selection.size)
        hasFilters -> stringResource(R.string.library_count_filtered, matchCount, catalogueSize)
        else -> pluralStringResource(R.plurals.library_count, catalogueSize, catalogueSize)
    }

/** The picker's confirm bar. */
@Composable
internal fun ConfirmSelectionBar(
    count: Int,
    replacing: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onConfirm,
            enabled = count > 0,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen),
        ) {
            Text(
                text = when {
                    replacing && count == 0 -> stringResource(R.string.library_confirm_replace_none)
                    replacing -> stringResource(R.string.library_confirm_replace)
                    count == 0 -> stringResource(R.string.library_confirm_none)
                    else -> pluralStringResource(R.plurals.library_confirm, count, count)
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
