package com.titan.feature.history.exercise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.ChipSection
import com.titan.core.ui.component.SheetDragHandle
import com.titan.core.ui.component.TitanFilterChip
import com.titan.core.ui.component.displayName
import com.titan.core.ui.component.label
import com.titan.core.ui.component.labelOrNull
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R

/** The custom-exercise form, in a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseFormSheet(
    draft: ExerciseDraft,
    muscleGroups: List<MuscleGroup>,
    onDraftChange: (ExerciseDraft) -> Unit,
    onSubmit: () -> Unit,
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
        ExerciseForm(
            draft = draft,
            muscleGroups = muscleGroups,
            onDraftChange = onDraftChange,
            onSubmit = onSubmit,
            onCancel = onDismiss,
        )
    }
}

/** Name, how it is measured, what it is done with, and what it works. */
@Composable
fun ExerciseForm(
    draft: ExerciseDraft,
    muscleGroups: List<MuscleGroup>,
    onDraftChange: (ExerciseDraft) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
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
        Text(
            text = if (draft.isNew) {
                stringResource(R.string.exercise_form_title_new)
            } else {
                stringResource(R.string.exercise_form_title_edit)
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
            value = draft.name,
            onValueChange = { onDraftChange(draft.copy(name = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.exercise_form_name)) },
            singleLine = true,
            isError = draft.isDuplicateName,
            supportingText = if (draft.isDuplicateName) {
                { Text(stringResource(R.string.exercise_form_name_duplicate)) }
            } else {
                null
            },
            shape = MaterialTheme.shapes.small,
            enabled = !draft.isSaving,
        )

        ChipSection(label = stringResource(R.string.exercise_form_type)) {
            ExerciseType.entries.forEach { type ->
                TitanFilterChip(
                    label = type.label(),
                    selected = type == draft.type,
                    onClick = { onDraftChange(draft.copy(type = type)) },
                )
            }
        }

        ChipSection(label = stringResource(R.string.exercise_form_equipment)) {
            EquipmentType.entries.forEach { equipment ->
                val label = equipment.labelOrNull() ?: return@forEach
                TitanFilterChip(
                    label = label,
                    selected = equipment == draft.equipment,
                    onClick = { onDraftChange(draft.copy(equipment = equipment)) },
                )
            }
        }

        ChipSection(label = stringResource(R.string.exercise_form_primary_muscle)) {
            muscleGroups.forEach { group ->
                TitanFilterChip(
                    label = group.displayName(),
                    selected = group.id == draft.primaryMuscleGroupId,
                    onClick = {
                        onDraftChange(
                            draft.copy(
                                primaryMuscleGroupId = group.id,
                                secondaryMuscleGroupIds = draft.secondaryMuscleGroupIds - group.id,
                            ),
                        )
                    },
                )
            }
        }

        ChipSection(label = stringResource(R.string.exercise_form_secondary_muscles)) {
            muscleGroups.forEach { group ->
                if (group.id == draft.primaryMuscleGroupId) return@forEach
                val selected = group.id in draft.secondaryMuscleGroupIds
                TitanFilterChip(
                    label = group.displayName(),
                    selected = selected,
                    multiple = true,
                    onClick = {
                        val next = if (selected) {
                            draft.secondaryMuscleGroupIds - group.id
                        } else {
                            draft.secondaryMuscleGroupIds + group.id
                        }
                        onDraftChange(draft.copy(secondaryMuscleGroupIds = next))
                    },
                )
            }
        }

        OutlinedTextField(
            value = draft.notes,
            onValueChange = { onDraftChange(draft.copy(notes = it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.exercise_form_notes)) },
            shape = MaterialTheme.shapes.small,
            enabled = !draft.isSaving,
            maxLines = NOTES_MAX_LINES,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )

        if (draft.saveFailed) {
            Text(
                text = stringResource(R.string.exercise_form_save_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            TextButton(
                onClick = onCancel,
                enabled = !draft.isSaving,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.exercise_form_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Button(
                onClick = onSubmit,
                enabled = draft.canSave,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = if (draft.isNew) {
                        stringResource(R.string.exercise_form_create)
                    } else {
                        stringResource(R.string.exercise_form_save)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** How many lines the notes field grows to before it scrolls. */
private const val NOTES_MAX_LINES = 4

// Previews

private const val PREVIEW_CHEST_ID = 1L
private const val PREVIEW_TRICEPS_ID = 2L
private const val PREVIEW_SHOULDERS_ID = 3L

private val PREVIEW_GROUPS = listOf(
    MuscleGroup(id = PREVIEW_CHEST_ID, name = "CHEST"),
    MuscleGroup(id = PREVIEW_TRICEPS_ID, name = "TRICEPS"),
    MuscleGroup(id = PREVIEW_SHOULDERS_ID, name = "SHOULDERS"),
    MuscleGroup(id = 4, name = "LATS"),
    MuscleGroup(id = 5, name = "QUADRICEPS"),
)

@Preview(name = "Exercise form - new", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
fun ExerciseFormPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseForm(
            draft = ExerciseDraft(
                name = "Hammer Strength incline press",
                equipment = EquipmentType.MACHINE,
                primaryMuscleGroupId = PREVIEW_CHEST_ID,
                secondaryMuscleGroupIds = setOf(PREVIEW_TRICEPS_ID, PREVIEW_SHOULDERS_ID),
            ),
            muscleGroups = PREVIEW_GROUPS,
            onDraftChange = {},
            onSubmit = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Exercise form - editing", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
fun ExerciseFormEditPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseForm(
            draft = ExerciseDraft(
                id = 42,
                name = "Hammer Strength incline press",
                equipment = EquipmentType.MACHINE,
                primaryMuscleGroupId = PREVIEW_CHEST_ID,
                secondaryMuscleGroupIds = setOf(PREVIEW_TRICEPS_ID),
                notes = "Seat on 3. Left arm lags — pause at the top.",
            ),
            muscleGroups = PREVIEW_GROUPS,
            onDraftChange = {},
            onSubmit = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Exercise form - duplicate name", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
fun ExerciseFormDuplicatePreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            ExerciseForm(
                draft = ExerciseDraft(name = "Bench Press", isDuplicateName = true),
                muscleGroups = PREVIEW_GROUPS,
                onDraftChange = {},
                onSubmit = {},
                onCancel = {},
            )
        }
    }
}
