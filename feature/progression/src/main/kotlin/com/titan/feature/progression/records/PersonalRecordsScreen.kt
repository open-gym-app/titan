package com.titan.feature.progression.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.TitanFilterChip
import com.titan.core.ui.component.TitanFilterChipRow
import com.titan.core.ui.component.label
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.records.component.PersonalRecordEntryRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun PersonalRecordsRoute(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PersonalRecordsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PersonalRecordsScreen(
        state = state,
        records = viewModel.records,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenExercise = onOpenExercise,
        modifier = modifier,
    )
}

/** Every personal record, newest first, filterable by kind. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalRecordsScreen(
    state: PersonalRecordsUiState,
    records: Flow<PagingData<PersonalRecordEntry>>,
    onEvent: (PersonalRecordsEvent) -> Unit,
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = records.collectAsLazyPagingItems()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.records_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.progression_detail_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            RecordsHeader(state = state)
            FilterChips(selected = state.filter, onSelect = { onEvent(PersonalRecordsEvent.FilterSelected(it)) })
            HairlineDivider()

            when {
                state.hasNoRecords -> RecordsEmptyState(
                    title = stringResource(R.string.records_empty_title),
                    body = stringResource(R.string.records_empty_body),
                )

                items.itemCount == 0 && items.loadState.refresh is LoadState.Error ->
                    RecordsErrorState(onRetry = items::retry)

                items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading ->
                    RecordsEmptyState(
                        title = stringResource(R.string.records_filtered_empty_title),
                        body = stringResource(R.string.records_filtered_empty_body),
                    )

                else -> RecordsList(items = items, onOpenExercise = onOpenExercise)
            }
        }
    }
}

@Composable
private fun RecordsHeader(
    state: PersonalRecordsUiState,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = TitanTheme.spacing.screen,
                vertical = TitanTheme.spacing.md,
            ),
    ) {
        Eyebrow(text = pluralStringResource(R.plurals.records_count, state.totalRecords, state.totalRecords))
    }
}

/** One chip per kind, plus `ALL`. */
@Composable
private fun FilterChips(
    selected: PrType?,
    onSelect: (PrType?) -> Unit,
    modifier: Modifier = Modifier,
) {
    TitanFilterChipRow(modifier = modifier.fillMaxWidth()) {
        item(key = ALL_CHIP_KEY) {
            TitanFilterChip(
                label = stringResource(R.string.records_filter_all),
                selected = selected == null,
                onClick = { onSelect(null) },
            )
        }
        items(PrType.entries, key = { it.name }) { type ->
            TitanFilterChip(
                label = type.label(),
                selected = selected == type,
                onClick = { onSelect(type) },
            )
        }
    }
}

/** A string. */
private const val ALL_CHIP_KEY = "all"

@Composable
private fun RecordsList(
    items: LazyPagingItems<PersonalRecordEntry>,
    onOpenExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        items(
            count = items.itemCount,
            key = { index -> items.peek(index)?.record?.id ?: index },
        ) { index ->
            val entry = items[index]
            if (entry != null) {
                PersonalRecordEntryRow(
                    entry = entry,
                    onClick = { onOpenExercise(entry.record.exerciseId) },
                )
                HairlineDivider()
            }
        }

        if (items.loadState.append is LoadState.Error) {
            item(key = APPEND_ERROR_KEY) {
                RecordsAppendError(onRetry = items::retry)
            }
        }
    }
}

/** A string. */
private const val APPEND_ERROR_KEY = "append-error"

@Composable
private fun RecordsAppendError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.screen, vertical = TitanTheme.spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.records_error_more),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RetryButton(onRetry = onRetry)
    }
}

@Composable
private fun RecordsEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    RecordsMessage(title = title, body = body, modifier = modifier)
}

/** The whole list failed to load, with the one thing the user can do about it. */
@Composable
private fun RecordsErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RecordsMessage(
        title = stringResource(R.string.records_error_title),
        body = stringResource(R.string.records_error_body),
        modifier = modifier,
        action = { RetryButton(onRetry = onRetry) },
    )
}

@Composable
private fun RecordsMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action?.invoke()
    }
}

/** The retry both failure states offer. */
@Composable
private fun RetryButton(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onRetry,
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Eyebrow(
            text = stringResource(R.string.records_error_action),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

// Previews

@Preview(name = "Personal records", showBackground = true, heightDp = 700)
@Composable
fun PersonalRecordsScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PreviewScreen(state = PersonalRecordsUiState(totalRecords = 4, isLoading = false))
    }
}

/** Every label at twice its size. */
@Preview(name = "Personal records - twice the font", showBackground = true, heightDp = 1200, fontScale = 2f)
@Composable
fun PersonalRecordsScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PreviewScreen(state = PersonalRecordsUiState(totalRecords = 4, isLoading = false))
    }
}

@Preview(name = "Personal records - dark", showBackground = true, heightDp = 700)
@Composable
fun PersonalRecordsScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        PreviewScreen(state = PersonalRecordsUiState(totalRecords = 4, isLoading = false))
    }
}

@Preview(name = "Personal records - filtered", showBackground = true, heightDp = 700)
@Composable
fun PersonalRecordsScreenFilteredPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PreviewScreen(
            state = PersonalRecordsUiState(
                filter = PrType.MAX_REPS,
                totalRecords = 4,
                isLoading = false,
            ),
        )
    }
}

@Preview(name = "Personal records - none yet", showBackground = true, heightDp = 700)
@Composable
fun PersonalRecordsScreenEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PreviewScreen(
            state = PersonalRecordsUiState(totalRecords = 0, isLoading = false),
            records = flowOf(PagingData.empty()),
        )
    }
}

/** The two failure states, drawn directly. */
@Preview(name = "Personal records - unreadable", showBackground = true, widthDp = 360)
@Composable
fun PersonalRecordsFailurePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        FailureCatalogue()
    }
}

@Preview(name = "Personal records - unreadable, dark", showBackground = true, widthDp = 360)
@Composable
fun PersonalRecordsFailureDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        FailureCatalogue()
    }
}

@Composable
private fun FailureCatalogue() {
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        RecordsErrorState(onRetry = {})
        HairlineDivider()
        RecordsAppendError(onRetry = {})
    }
}

@Composable
private fun PreviewScreen(
    state: PersonalRecordsUiState,
    records: Flow<PagingData<PersonalRecordEntry>> = flowOf(PagingData.from(previewRecordEntries())),
) {
    PersonalRecordsScreen(
        state = state,
        records = records,
        onEvent = {},
        onBack = {},
        onOpenExercise = {},
    )
}
