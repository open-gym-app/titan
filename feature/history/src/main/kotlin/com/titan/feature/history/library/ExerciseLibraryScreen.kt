package com.titan.feature.history.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.ExerciseListItem
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PrValue
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanSearchField
import com.titan.core.ui.component.displayName
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.exercise.ExerciseFormSheet
import com.titan.feature.history.library.component.ConfirmSelectionBar
import com.titan.feature.history.library.component.LibraryFilterSheet
import com.titan.feature.history.library.component.LibraryHeader
import com.titan.feature.history.library.component.PickerTopBar

/**
 * The exercise library, wired to its ViewModel.
 *
 * @param onBack leave the screen.
 * @param selecting whether the screen is being used as a picker.
 * @param singleSelection whether the picker is filling one slot, in which case it takes one exercise.
 * @param onExerciseClick open an exercise's detail screen.
 * @param onSelectionConfirmed the picker's result: the chosen ids, in the order they were picked.
 * @param addedExerciseId an exercise the detail screen said to add, on the way back from it.
 */
@Composable
fun ExerciseLibraryRoute(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    selecting: Boolean = false,
    singleSelection: Boolean = false,
    onExerciseClick: ((exerciseId: Long) -> Unit)? = null,
    onSelectionConfirmed: (List<Long>) -> Unit = {},
    addedExerciseId: Long? = null,
    onAddedExerciseHandled: () -> Unit = {},
    viewModel: ExerciseLibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(addedExerciseId, singleSelection) {
        if (addedExerciseId != null) {
            viewModel.onEvent(
                ExerciseLibraryEvent.ExerciseSelected(addedExerciseId, exclusive = singleSelection),
            )
            onAddedExerciseHandled()
        }
    }

    ExerciseLibraryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        selecting = selecting,
        singleSelection = singleSelection,
        onExerciseClick = onExerciseClick,
        onSelectionConfirmed = onSelectionConfirmed,
        modifier = modifier,
    )
}

/** Every exercise the app knows, searchable, filterable, and grouped by what it trains. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseLibraryScreen(
    state: ExerciseLibraryUiState,
    onEvent: (ExerciseLibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    selecting: Boolean = false,
    singleSelection: Boolean = false,
    onExerciseClick: ((exerciseId: Long) -> Unit)? = null,
    onSelectionConfirmed: (List<Long>) -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message
    val messageText = message?.let { stringResource(it.labelRes()) }

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }

    var searchFocusRequested by remember { mutableStateOf(false) }

    LaunchedEffect(message, messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            onEvent(ExerciseLibraryEvent.MessageShown)
        }
    }

    LaunchedEffect(searchFocusRequested) {
        if (searchFocusRequested) {
            searchFocus.requestFocus()
            searchFocusRequested = false
        }
    }

    val onToggleSearch = {
        if (searchExpanded && state.query.isNotEmpty()) {
            onEvent(ExerciseLibraryEvent.QueryChanged(""))
        }
        searchExpanded = !searchExpanded
        searchFocusRequested = searchExpanded
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = if (selecting) {
            ScaffoldDefaults.contentWindowInsets
        } else {
            WindowInsets(left = 0, top = 0, right = 0, bottom = 0)
        },
        topBar = {
            Column {
                if (selecting) {
                    PickerTopBar(
                        state = state,
                        replacing = singleSelection,
                        searchExpanded = searchExpanded,
                        onBack = onBack,
                        onToggleSearch = onToggleSearch,
                        onOpenFilters = { filtersOpen = true },
                        onNewExercise = { onEvent(ExerciseLibraryEvent.NewExerciseRequested) },
                    )
                } else {
                    LibraryHeader(
                        state = state,
                        searchExpanded = searchExpanded,
                        onToggleSearch = onToggleSearch,
                        onOpenFilters = { filtersOpen = true },
                        onNewExercise = { onEvent(ExerciseLibraryEvent.NewExerciseRequested) },
                    )
                }

                AnimatedVisibility(visible = searchExpanded) {
                    TitanSearchField(
                        query = state.query,
                        onQueryChange = { onEvent(ExerciseLibraryEvent.QueryChanged(it)) },
                        placeholder = stringResource(R.string.library_search_placeholder),
                        focusRequester = searchFocus,
                        modifier = Modifier.padding(
                            horizontal = TitanTheme.spacing.screen,
                            vertical = TitanTheme.spacing.md,
                        ),
                    )
                }
            }
        },
        bottomBar = {
            if (selecting) {
                ConfirmSelectionBar(
                    count = state.selection.size,
                    replacing = singleSelection,
                    onConfirm = { onSelectionConfirmed(state.selection) },
                )
            }
        },
    ) { innerPadding ->
        LibraryList(
            state = state,
            onEvent = onEvent,
            selecting = selecting,
            singleSelection = singleSelection,
            onExerciseClick = onExerciseClick,
            modifier = Modifier.padding(innerPadding),
        )
    }

    if (filtersOpen) {
        LibraryFilterSheet(
            state = state,
            onEvent = onEvent,
            onDismiss = { filtersOpen = false },
        )
    }

    val draft = state.draft
    if (draft != null) {
        ExerciseFormSheet(
            draft = draft,
            muscleGroups = state.muscleGroups,
            onDraftChange = { onEvent(ExerciseLibraryEvent.NewExerciseChanged(it)) },
            onSubmit = { onEvent(ExerciseLibraryEvent.NewExerciseSubmitted) },
            onDismiss = { onEvent(ExerciseLibraryEvent.NewExerciseDismissed) },
        )
    }
}

/** The results, and nothing else. */
@Composable
private fun LibraryList(
    state: ExerciseLibraryUiState,
    onEvent: (ExerciseLibraryEvent) -> Unit,
    selecting: Boolean,
    singleSelection: Boolean,
    onExerciseClick: ((exerciseId: Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        if (state.sections.isEmpty()) {
            if (!state.isLoading) {
                item(key = EMPTY_KEY) {
                    LibraryEmptyState(
                        hasFilters = state.hasFilters,
                        onClearFilters = {
                            onEvent(ExerciseLibraryEvent.SearchAndFiltersCleared)
                        },
                    )
                }
            }
            return@LazyColumn
        }

        state.sections.forEach { section ->
            item(key = "section-${section.muscleGroup?.id ?: UNLINKED_SECTION_KEY}") {
                SectionHeader(section = section)
            }
            items(
                items = section.exercises,
                key = { it.exercise.id },
            ) { item ->
                ExerciseRow(
                    item = item,
                    selecting = selecting,
                    singleSelection = singleSelection,
                    selected = item.exercise.id in state.selection,
                    onToggle = {
                        onEvent(
                            ExerciseLibraryEvent.ExerciseToggled(
                                exerciseId = item.exercise.id,
                                exclusive = singleSelection,
                            ),
                        )
                    },
                    onClick = onExerciseClick,
                )
                HairlineDivider()
            }
        }

        item(key = FOOTER_KEY) {
            Spacer(modifier = Modifier.height(TitanTheme.spacing.section))
        }
    }
}

/** `CHEST · 12`, with the shared [SectionHeading]'s rule running out to the margin. */
@Composable
private fun SectionHeader(
    section: ExerciseSection,
    modifier: Modifier = Modifier,
) {
    val name = section.muscleGroup?.displayName() ?: stringResource(R.string.library_section_unlinked)
    val heading = stringResource(R.string.library_section_header, name, section.exercises.size)

    SectionHeading(
        text = heading,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(
            start = TitanTheme.spacing.screen,
            end = TitanTheme.spacing.screen,
            top = TitanTheme.spacing.section,
            bottom = TitanTheme.spacing.md,
        ),
    )
}

/** One exercise. */
@Composable
private fun ExerciseRow(
    item: LibraryExercise,
    selecting: Boolean,
    singleSelection: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
    onClick: ((exerciseId: Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ExerciseListItem(
        exercise = item.exercise,
        muscleGroups = item.muscleGroups,
        lastPerformed = "",
        onClick = if (selecting) null else onClick?.let { { it(item.exercise.id) } },
        trailing = {
            when {
                selecting -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onClick != null) {
                        IconButton(onClick = { onClick(item.exercise.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = stringResource(
                                    R.string.library_details,
                                    item.exercise.name,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (singleSelection) {
                        RadioButton(selected = selected, onClick = null)
                    } else {
                        Checkbox(checked = selected, onCheckedChange = null)
                    }
                }

                item.record != null -> PrValue(record = item.record)
            }
        },
        modifier = if (selecting) {
            modifier.toggleable(
                value = selected,
                role = if (singleSelection) Role.RadioButton else Role.Checkbox,
                onValueChange = { onToggle() },
            )
        } else {
            modifier
        },
    )
}

/** The two empty states, which are not the same state. */
@Composable
private fun LibraryEmptyState(
    hasFilters: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hasFilters) {
        EmptyState(
            glyph = stringResource(R.string.library_glyph_search),
            title = stringResource(R.string.library_no_results_title),
            description = stringResource(R.string.library_no_results_description),
            actionLabel = stringResource(R.string.library_clear_filters),
            action = onClearFilters,
            modifier = modifier,
        )
    } else {
        EmptyState(
            glyph = stringResource(R.string.library_glyph_empty),
            title = stringResource(R.string.library_empty_title),
            description = stringResource(R.string.library_empty_description),
            modifier = modifier,
        )
    }
}

private fun ExerciseLibraryMessage.labelRes(): Int =
    when (this) {
        ExerciseLibraryMessage.EXERCISE_CREATED -> R.string.library_exercise_created
        ExerciseLibraryMessage.SAVE_FAILED -> R.string.library_save_failed
    }

private const val EMPTY_KEY = "empty"
private const val FOOTER_KEY = "footer"

/** The section for exercises the catalogue links to no muscle. */
private const val UNLINKED_SECTION_KEY = "unlinked"

// Previews

private const val PREVIEW_BENCH_ID = 1L
private const val PREVIEW_FLY_ID = 2L
private const val PREVIEW_INCLINE_ID = 3L
private const val PREVIEW_PULL_UP_ID = 4L
private const val PREVIEW_ROW_ID = 5L

private fun previewGroup(
    id: Long,
    name: String,
) = MuscleGroup(id = id, name = name)

private val PREVIEW_CHEST = previewGroup(id = 1, name = "CHEST")
private val PREVIEW_TRICEPS = previewGroup(id = 2, name = "TRICEPS")
private val PREVIEW_LATS = previewGroup(id = 3, name = "LATS")

private val PREVIEW_TAXONOMY = listOf(PREVIEW_CHEST, PREVIEW_LATS, PREVIEW_TRICEPS)

private fun previewExercise(
    id: Long,
    name: String,
    equipment: EquipmentType,
    primary: MuscleGroup,
    secondary: MuscleGroup? = null,
    record: PersonalRecord? = null,
) = LibraryExercise(
    exercise = Exercise(id = id, name = name, equipmentType = equipment),
    muscleGroups = listOfNotNull(
        ExerciseMuscleGroupLink(primary, isPrimary = true),
        secondary?.let { ExerciseMuscleGroupLink(it, isPrimary = false) },
    ),
    record = record,
)

/** What the seed ships. */
internal const val SEEDED_CATALOGUE_SIZE = 873

private const val BENCH_PR_MILLIGRAMS = 92_000_000L
private const val INCLINE_PR_MILLIGRAMS = 28_000_000L

private fun previewRecord(
    exerciseId: Long,
    weight: Long,
) = PersonalRecord(
    id = exerciseId,
    exerciseId = exerciseId,
    workoutSetId = exerciseId,
    type = PrType.MAX_WEIGHT,
    weight = weight,
    achievedAt = 0,
)

private val PREVIEW_STATE = ExerciseLibraryUiState(
    muscleGroups = PREVIEW_TAXONOMY,
    equipmentTypes = listOf(EquipmentType.BARBELL, EquipmentType.DUMBBELL, EquipmentType.CABLE),
    sections = listOf(
        ExerciseSection(
            muscleGroup = PREVIEW_CHEST,
            exercises = listOf(
                previewExercise(
                    id = PREVIEW_BENCH_ID,
                    name = "Barbell bench press",
                    equipment = EquipmentType.BARBELL,
                    primary = PREVIEW_CHEST,
                    secondary = PREVIEW_TRICEPS,
                    record = previewRecord(PREVIEW_BENCH_ID, BENCH_PR_MILLIGRAMS),
                ),
                previewExercise(PREVIEW_FLY_ID, "Cable fly", EquipmentType.CABLE, PREVIEW_CHEST),
                previewExercise(
                    id = PREVIEW_INCLINE_ID,
                    name = "Incline dumbbell press",
                    equipment = EquipmentType.DUMBBELL,
                    primary = PREVIEW_CHEST,
                    record = previewRecord(PREVIEW_INCLINE_ID, INCLINE_PR_MILLIGRAMS),
                ),
            ),
        ),
        ExerciseSection(
            muscleGroup = PREVIEW_LATS,
            exercises = listOf(
                previewExercise(
                    id = PREVIEW_PULL_UP_ID,
                    name = "Pull-up",
                    equipment = EquipmentType.BODYWEIGHT,
                    primary = PREVIEW_LATS,
                ),
                previewExercise(PREVIEW_ROW_ID, "Barbell row", EquipmentType.BARBELL, PREVIEW_LATS),
            ),
        ),
    ),
    catalogueSize = SEEDED_CATALOGUE_SIZE,
    matchCount = 5,
    isLoading = false,
)

@Preview(name = "Exercise library", showBackground = true)
@Composable
fun ExerciseLibraryScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseLibraryScreen(state = PREVIEW_STATE, onEvent = {}, onExerciseClick = {})
    }
}

/** Every label at twice its size. */
@Preview(name = "Exercise library - twice the font", showBackground = true, heightDp = 900, fontScale = 2f)
@Composable
fun ExerciseLibraryScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseLibraryScreen(state = PREVIEW_STATE, onEvent = {}, onExerciseClick = {})
    }
}

/** The picker at 2x: the row that carries a checkbox and an info button is the one to watch. */
@Preview(name = "Exercise picker - twice the font", showBackground = true, heightDp = 900, fontScale = 2f)
@Composable
fun ExercisePickerLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseLibraryScreen(
            state = PREVIEW_STATE.copy(selection = listOf(PREVIEW_BENCH_ID, PREVIEW_PULL_UP_ID)),
            onEvent = {},
            onBack = {},
            selecting = true,
            onExerciseClick = {},
        )
    }
}

@Preview(name = "Exercise library - dark", showBackground = true)
@Composable
fun ExerciseLibraryScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ExerciseLibraryScreen(state = PREVIEW_STATE, onEvent = {}, onExerciseClick = {})
    }
}

@Preview(name = "Exercise library - selecting", showBackground = true)
@Composable
fun ExerciseLibraryScreenSelectingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseLibraryScreen(
            state = PREVIEW_STATE.copy(selection = listOf(PREVIEW_BENCH_ID, PREVIEW_PULL_UP_ID)),
            onEvent = {},
            onBack = {},
            selecting = true,
            onExerciseClick = {},
        )
    }
}

@Preview(name = "Exercise library - filtered", showBackground = true)
@Composable
fun ExerciseLibraryScreenFilteredPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseLibraryScreen(
            state = PREVIEW_STATE.copy(
                selectedMuscleGroupId = PREVIEW_LATS.id,
                selectedEquipment = setOf(EquipmentType.CABLE),
                sections = emptyList(),
                matchCount = 0,
            ),
            onEvent = {},
        )
    }
}

@Preview(name = "Exercise library - empty catalogue", showBackground = true)
@Composable
fun ExerciseLibraryScreenEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseLibraryScreen(state = ExerciseLibraryUiState(isLoading = false), onEvent = {})
    }
}
