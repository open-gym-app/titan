package com.titan.feature.history.library.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.ChipSection
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.SheetDragHandle
import com.titan.core.ui.component.TitanFilterChip
import com.titan.core.ui.component.displayName
import com.titan.core.ui.component.labelOrNull
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.library.ExerciseLibraryEvent
import com.titan.feature.history.library.ExerciseLibraryUiState
import com.titan.feature.history.library.SEEDED_CATALOGUE_SIZE

/** Every filter the library has, in a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryFilterSheet(
    state: ExerciseLibraryUiState,
    onEvent: (ExerciseLibraryEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { SheetDragHandle() },
    ) {
        LibraryFilterPanel(state = state, onEvent = onEvent, onDone = onDismiss)
    }
}

/** The two vocabularies, each under its own heading, each wrapped. */
@Composable
internal fun LibraryFilterPanel(
    state: ExerciseLibraryUiState,
    onEvent: (ExerciseLibraryEvent) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TitanTheme.spacing.screen)
            .padding(bottom = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.library_filters),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (state.hasChipFilters) {
                TextButton(onClick = { onEvent(ExerciseLibraryEvent.FiltersReset) }) {
                    Eyebrow(
                        text = stringResource(R.string.library_filters_clear),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        ChipSection(label = stringResource(R.string.library_filter_muscle)) {
            TitanFilterChip(
                label = stringResource(R.string.library_filter_all),
                selected = state.selectedMuscleGroupId == null,
                onClick = { onEvent(ExerciseLibraryEvent.MuscleFilterSelected(null)) },
            )
            state.muscleGroups.forEach { group ->
                TitanFilterChip(
                    label = group.displayName(),
                    selected = group.id == state.selectedMuscleGroupId,
                    onClick = {
                        val next = group.id.takeIf { it != state.selectedMuscleGroupId }
                        onEvent(ExerciseLibraryEvent.MuscleFilterSelected(next))
                    },
                )
            }
        }

        ChipSection(label = stringResource(R.string.library_filter_equipment)) {
            state.equipmentTypes.forEach { equipment ->
                val label = equipment.labelOrNull() ?: return@forEach
                TitanFilterChip(
                    label = label,
                    selected = equipment in state.selectedEquipment,
                    onClick = { onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(equipment)) },
                    multiple = true,
                )
            }
        }

        Button(
            onClick = onDone,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = pluralStringResource(
                    R.plurals.library_filters_done,
                    state.matchCount,
                    state.matchCount,
                ),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

// Previews

private const val PREVIEW_CHEST_ID = 1L

private val PREVIEW_TAXONOMY = listOf(
    MuscleGroup(id = PREVIEW_CHEST_ID, name = "CHEST"),
    MuscleGroup(id = 2, name = "LATS"),
    MuscleGroup(id = 3, name = "TRICEPS"),
    MuscleGroup(id = 4, name = "BICEPS"),
    MuscleGroup(id = 5, name = "SHOULDERS"),
    MuscleGroup(id = 6, name = "QUADRICEPS"),
    MuscleGroup(id = 7, name = "HAMSTRINGS"),
    MuscleGroup(id = 8, name = "GLUTES"),
    MuscleGroup(id = 9, name = "CALVES"),
    MuscleGroup(id = 10, name = "ABDOMINALS"),
    MuscleGroup(id = 11, name = "LOWER BACK"),
    MuscleGroup(id = 12, name = "FOREARMS"),
)

private val PREVIEW_STATE = ExerciseLibraryUiState(
    muscleGroups = PREVIEW_TAXONOMY,
    equipmentTypes = listOf(
        EquipmentType.BARBELL,
        EquipmentType.DUMBBELL,
        EquipmentType.CABLE,
        EquipmentType.MACHINE,
        EquipmentType.BODYWEIGHT,
        EquipmentType.KETTLEBELL,
        EquipmentType.BAND,
    ),
    catalogueSize = SEEDED_CATALOGUE_SIZE,
    matchCount = SEEDED_CATALOGUE_SIZE,
    isLoading = false,
)

/** On `surface`. */
@Composable
private fun FilterPanelPreview(state: ExerciseLibraryUiState) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        LibraryFilterPanel(state = state, onEvent = {}, onDone = {})
    }
}

@Preview(name = "Library filters", showBackground = true, widthDp = 360)
@Composable
fun LibraryFilterPanelPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        FilterPanelPreview(PREVIEW_STATE)
    }
}

@Preview(name = "Library filters - narrowed, dark", showBackground = true, widthDp = 360)
@Composable
fun LibraryFilterPanelNarrowedPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        FilterPanelPreview(
            PREVIEW_STATE.copy(
                selectedMuscleGroupId = PREVIEW_CHEST_ID,
                selectedEquipment = setOf(EquipmentType.BARBELL, EquipmentType.DUMBBELL),
                matchCount = 9,
            ),
        )
    }
}
