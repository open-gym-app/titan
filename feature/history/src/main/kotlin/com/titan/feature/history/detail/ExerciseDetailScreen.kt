package com.titan.feature.history.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.DifficultyLevel
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.MechanicType
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SuggestionReason
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.ExerciseHeroImage
import com.titan.core.ui.component.MetaEntry
import com.titan.core.ui.component.MetaGrid
import com.titan.core.ui.component.NotesCard
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.label
import com.titan.core.ui.component.labelOrNull
import com.titan.core.ui.component.trackedLabel
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.detail.component.MusclesWorkedCard
import com.titan.feature.history.detail.component.NextTargetCard
import com.titan.feature.history.detail.component.PersonalRecordsCard
import com.titan.feature.history.exercise.ExerciseFormSheet
import kotlinx.coroutines.flow.filterNotNull

/**
 * One exercise, wired to its ViewModel.
 *
 * @param onBack leave the screen.
 * @param onAddToSession add this exercise to the workout being assembled, or null when there is no workout being
 *   assembled.
 * @param onOpenPlateCalculator the shortcut into the plate calculator.
 * @param onViewProgression the shortcut into this exercise's progression, which lives in `:feature:progression` and is
 *   reached through `exerciseDetailGraph`.
 */
@Composable
fun ExerciseDetailRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToSession: (() -> Unit)? = null,
    onOpenPlateCalculator: (() -> Unit)? = null,
    onViewProgression: (() -> Unit)? = null,
    viewModel: ExerciseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ExerciseDetailScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onAddToSession = onAddToSession,
        onOpenPlateCalculator = onOpenPlateCalculator,
        onViewProgression = onViewProgression,
        modifier = modifier,
    )
}

/** Everything the app knows about one exercise, and everything the user may write to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    state: ExerciseDetailUiState,
    onEvent: (ExerciseDetailEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToSession: (() -> Unit)? = null,
    onOpenPlateCalculator: (() -> Unit)? = null,
    onViewProgression: (() -> Unit)? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message?.let { stringResource(it.textRes()) }

    val currentMessage by rememberUpdatedState(message)
    LaunchedEffect(Unit) {
        snapshotFlow { currentMessage }
            .filterNotNull()
            .collect { text ->
                onEvent(ExerciseDetailEvent.MessageShown)
                snackbarHostState.showSnackbar(text)
            }
    }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onBack()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            ExerciseDetailTopBar(
                title = state.exercise?.name.orEmpty(),
                canEdit = state.canEdit,
                onBack = onBack,
                onEdit = { onEvent(ExerciseDetailEvent.EditRequested) },
                onDelete = { onEvent(ExerciseDetailEvent.DeleteRequested) },
            )
        },
        bottomBar = {
            if (onAddToSession != null && state.exercise != null) {
                AddToSessionBar(onAddToSession = onAddToSession)
            }
        },
    ) { innerPadding ->
        val exercise = state.exercise

        when {
            state.isLoading -> Unit

            state.isMissing -> EmptyState(
                glyph = stringResource(R.string.detail_glyph_missing),
                title = stringResource(R.string.detail_missing_title),
                description = stringResource(R.string.detail_missing_description),
                modifier = Modifier.padding(innerPadding),
            )

            exercise == null -> Unit

            else -> ExerciseDetailBody(
                state = state,
                exercise = exercise,
                onEvent = onEvent,
                onOpenPlateCalculator = onOpenPlateCalculator,
                onViewProgression = onViewProgression,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }

    val editDraft = state.editDraft
    if (editDraft != null) {
        ExerciseFormSheet(
            draft = editDraft,
            muscleGroups = state.taxonomy,
            onDraftChange = { onEvent(ExerciseDetailEvent.EditChanged(it)) },
            onSubmit = { onEvent(ExerciseDetailEvent.EditSubmitted) },
            onDismiss = { onEvent(ExerciseDetailEvent.EditDismissed) },
        )
    }

    if (state.confirmingDelete) {
        DeleteExerciseDialog(
            name = state.exercise?.name.orEmpty(),
            isDeleting = state.isDeleting,
            onConfirm = { onEvent(ExerciseDetailEvent.DeleteConfirmed) },
            onDismiss = { onEvent(ExerciseDetailEvent.DeleteDismissed) },
        )
    }
}

@Composable
private fun ExerciseDetailBody(
    state: ExerciseDetailUiState,
    exercise: Exercise,
    onEvent: (ExerciseDetailEvent) -> Unit,
    onOpenPlateCalculator: (() -> Unit)?,
    onViewProgression: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        if (exercise.icon != null) {
            ExerciseHeroImage(exercise = exercise)
        }

        if (state.muscleLinks.isNotEmpty()) {
            Section(title = stringResource(R.string.detail_section_muscles)) {
                MusclesWorkedCard(
                    primary = state.primaryMuscles,
                    secondary = state.secondaryMuscles,
                )
            }
        }

        MetaGrid(entries = exercise.metaEntries())

        ExerciseTools(
            onOpenPlateCalculator = onOpenPlateCalculator
                ?.takeIf { exercise.equipmentType?.isPlateLoaded == true },
            onViewProgression = onViewProgression,
        )

        state.nextTarget?.let { target ->
            Section(title = stringResource(R.string.detail_section_next_target)) {
                NextTargetCard(target = target)
            }
        }

        if (state.records.isNotEmpty()) {
            Section(title = stringResource(R.string.detail_section_records)) {
                PersonalRecordsCard(records = state.records)
            }
        }

        if (state.instructionSteps.isNotEmpty()) {
            Section(title = stringResource(R.string.detail_section_instructions)) {
                InstructionsCard(steps = state.instructionSteps)
            }
        }

        Section(title = stringResource(R.string.detail_section_notes)) {
            NotesCard(
                notes = exercise.notes,
                draft = state.notesDraft,
                isSaving = state.isSavingNotes,
                emptyPrompt = stringResource(R.string.detail_notes_empty),
                fieldLabel = stringResource(R.string.detail_notes_label),
                onEdit = { onEvent(ExerciseDetailEvent.NoteEditRequested) },
                onDraftChange = { onEvent(ExerciseDetailEvent.NoteChanged(it)) },
                onSave = { onEvent(ExerciseDetailEvent.NoteSaved) },
                onCancel = { onEvent(ExerciseDetailEvent.NoteEditCancelled) },
            )
        }
    }
}

/** A [SectionHeading] and the block it introduces, at the gap the design gives that pair. */
@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(text = title)
        content()
    }
}

/** The facts, in the order a lifter asks for them. */
@Composable
private fun Exercise.metaEntries(): List<MetaEntry> =
    listOfNotNull(
        discipline?.let { MetaEntry(stringResource(R.string.detail_meta_discipline), it.label()) },
        equipmentType?.labelOrNull()
            ?.let { MetaEntry(stringResource(R.string.detail_meta_equipment), it) },
        mechanicType?.let { MetaEntry(stringResource(R.string.detail_meta_mechanic), it.label()) },
        difficultyLevel?.let { MetaEntry(stringResource(R.string.detail_meta_difficulty), it.label()) },
        MetaEntry(stringResource(R.string.detail_meta_tracked), type.trackedLabel()),
    )

/** The two jumps off this screen, drawn only where there is somewhere to jump to. */
@Composable
private fun ExerciseTools(
    onOpenPlateCalculator: (() -> Unit)?,
    onViewProgression: (() -> Unit)?,
) {
    if (onOpenPlateCalculator == null && onViewProgression == null) return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        if (onOpenPlateCalculator != null) {
            OutlinedButton(
                onClick = onOpenPlateCalculator,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.detail_plate_calculator),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (onViewProgression != null) {
            OutlinedButton(
                onClick = onViewProgression,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.detail_progression),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** The bundled how-to, numbered. */
@Composable
private fun InstructionsCard(steps: List<String>) {
    TitanCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                    Text(
                        text = formatCount(index + 1),
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(STEP_NUMBER_WIDTH),
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The exercise's own bar: the way back, its name, and — for a custom one — the two ways to change it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseDetailTopBar(
    title: String,
    canEdit: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.detail_back),
                    )
                }
            },
            actions = {
                if (canEdit) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.detail_edit),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.detail_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The picker's answer, as a bar. */
@Composable
private fun AddToSessionBar(onAddToSession: () -> Unit) {
    Column(modifier = Modifier.navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onAddToSession,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen),
        ) {
            Text(
                text = stringResource(R.string.detail_add_to_session),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** The confirmation for the one destructive action on this screen. */
@Composable
private fun DeleteExerciseDialog(
    name: String,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.detail_delete_title)) },
        text = { Text(stringResource(R.string.detail_delete_body, name)) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                Text(
                    text = stringResource(R.string.detail_delete_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(stringResource(R.string.detail_delete_cancel))
            }
        },
        shape = MaterialTheme.shapes.large,
    )
}

private fun ExerciseDetailMessage.textRes(): Int =
    when (this) {
        ExerciseDetailMessage.NOTES_SAVE_FAILED -> R.string.detail_notes_save_failed
        ExerciseDetailMessage.EXERCISE_UPDATED -> R.string.detail_exercise_updated
        ExerciseDetailMessage.EXERCISE_SAVE_FAILED -> R.string.detail_exercise_save_failed
        ExerciseDetailMessage.DELETE_FAILED -> R.string.detail_delete_failed
    }

/** The width of a step's number. */
private val STEP_NUMBER_WIDTH = 20.dp

/** How many lines the title wraps to. */
private const val TITLE_MAX_LINES = 2

// Previews

private fun previewMuscle(
    id: Long,
    name: String,
) = MuscleGroup(id = id, name = name)

private val PREVIEW_CHEST = previewMuscle(1, "CHEST")
private val PREVIEW_TRICEPS = previewMuscle(2, "TRICEPS")
private val PREVIEW_SHOULDERS = previewMuscle(3, "SHOULDERS")

private val PREVIEW_BENCH = Exercise(
    id = 1,
    name = "Barbell Bench Press",
    type = ExerciseType.STRENGTH,
    discipline = Discipline.POWERLIFTING,
    equipmentType = EquipmentType.BARBELL,
    mechanicType = MechanicType.COMPOUND,
    difficultyLevel = DifficultyLevel.INTERMEDIATE,
    notes = "Seat the scapula before unracking. Left side lags on the last set.",
    instructions = "Lie back on a flat bench holding a barbell in the rack above you.\n" +
        "Grip the bar slightly wider than shoulder width and unrack it.\n" +
        "Lower the bar to the middle of your chest, elbows tucked to about 45 degrees.\n" +
        "Press back to lockout, keeping your feet planted and your glutes on the bench.",
    icon = "seed/images/Barbell_Bench_Press_Medium_Grip.webp",
)

private val PREVIEW_BENCH_STATE = ExerciseDetailUiState(
    exercise = PREVIEW_BENCH,
    muscleLinks = listOf(
        ExerciseMuscleGroupLink(PREVIEW_CHEST, isPrimary = true),
        ExerciseMuscleGroupLink(PREVIEW_SHOULDERS, isPrimary = false),
        ExerciseMuscleGroupLink(PREVIEW_TRICEPS, isPrimary = false),
    ),
    nextTarget = LoadSuggestion(
        weight = 82_500_000,
        reps = 3,
        reason = SuggestionReason.INCREASE,
        previousWeight = 80_000_000,
        basis = PastPerformance(
            List(3) { index ->
                WorkoutSet(
                    sessionExerciseId = 1,
                    setNumber = index + 1,
                    reps = 6,
                    weight = 80_000_000,
                    isCompleted = true,
                    completedAt = PREVIEW_RECORD_AT,
                    createdAt = PREVIEW_RECORD_AT,
                    updatedAt = PREVIEW_RECORD_AT,
                )
            },
        ),
    ),
    records = listOf(
        PersonalRecord(
            id = 1,
            exerciseId = 1,
            workoutSetId = 1,
            type = PrType.MAX_WEIGHT,
            weight = 92_000_000,
            achievedAt = PREVIEW_RECORD_AT,
        ),
        PersonalRecord(
            id = 2,
            exerciseId = 1,
            workoutSetId = 2,
            type = PrType.MAX_REPS,
            reps = 12,
            achievedAt = PREVIEW_RECORD_AT,
        ),
    ),
    isLoading = false,
)

/** 2026-04-21. */
private const val PREVIEW_RECORD_AT = 1_776_729_600_000L

/** What the user authors: a name, how it is logged, and nothing else the seed would supply. */
private val PREVIEW_CUSTOM_STATE = ExerciseDetailUiState(
    exercise = Exercise(
        id = 2,
        name = "Hammer Strength incline press",
        equipmentType = EquipmentType.MACHINE,
        isCustom = true,
    ),
    muscleLinks = listOf(ExerciseMuscleGroupLink(PREVIEW_CHEST, isPrimary = true)),
    isLoading = false,
)

/** Tall enough to capture the whole screen; a preview clips at the device height otherwise. */
private const val FULL_SCREEN_HEIGHT_DP = 1600

@Preview(name = "Exercise detail", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ExerciseDetailScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(state = PREVIEW_BENCH_STATE, onEvent = {}, onBack = {})
    }
}

/** Every label at twice its size. */
@Preview(
    name = "Exercise detail - twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    fontScale = 2f,
)
@Composable
fun ExerciseDetailScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(state = PREVIEW_BENCH_STATE, onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise detail - dark", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ExerciseDetailScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ExerciseDetailScreen(state = PREVIEW_BENCH_STATE, onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise detail - from the picker", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ExerciseDetailScreenPickingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(
            state = PREVIEW_BENCH_STATE,
            onEvent = {},
            onBack = {},
            onAddToSession = {},
            onOpenPlateCalculator = {},
        )
    }
}

@Preview(name = "Exercise detail - custom, sparse", showBackground = true)
@Composable
fun ExerciseDetailScreenCustomPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(state = PREVIEW_CUSTOM_STATE, onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise detail - editing the note", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ExerciseDetailScreenNoteEditPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(
            state = PREVIEW_BENCH_STATE.copy(notesDraft = "Seat the scapula before unracking."),
            onEvent = {},
            onBack = {},
        )
    }
}

@Preview(name = "Exercise detail - deleting", showBackground = true)
@Composable
fun ExerciseDetailScreenDeletePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(
            state = PREVIEW_CUSTOM_STATE.copy(confirmingDelete = true),
            onEvent = {},
            onBack = {},
        )
    }
}

@Preview(name = "Exercise detail - no such exercise", showBackground = true)
@Composable
fun ExerciseDetailScreenMissingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseDetailScreen(
            state = ExerciseDetailUiState(isLoading = false),
            onEvent = {},
            onBack = {},
        )
    }
}
