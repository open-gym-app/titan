package com.titan.feature.history.template

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.CollapsedReorderRow
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.ReorderState
import com.titan.core.ui.component.ReorderableItem
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.SupersetLink
import com.titan.core.ui.component.TemplateNameDialog
import com.titan.core.ui.component.TemplateRow
import com.titan.core.ui.component.rememberReorderState
import com.titan.core.ui.component.reorderable
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.template.component.DiscardTemplateEditsDialog
import com.titan.feature.history.template.component.TemplateExerciseCard
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.minutes

/**
 * The template editor, wired to its ViewModel.
 *
 * @param onExit the screen is done with.
 * @param onPickExercises push the exercise picker, saying which of the two questions it is being asked: `true` fills
 *   one slot — a swap on an exercise already in the plan — and draws the picker as a single choice; `false` adds to the
 *   plan.
 * @param pickedExerciseIds what the picker came back with, or null when it has not answered.
 * @param onPickedExercisesHandled the answer has been applied and should be forgotten.
 */
@Composable
fun TemplateEditorRoute(
    onExit: () -> Unit,
    onPickExercises: (replacing: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pickedExerciseIds: List<Long>? = null,
    onPickedExercisesHandled: () -> Unit = {},
    viewModel: TemplateEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(pickedExerciseIds) {
        val picked = pickedExerciseIds ?: return@LaunchedEffect
        viewModel.uiState.first { !it.isLoading && !it.isSaving }
        viewModel.onEvent(TemplateEditorEvent.ExercisesPicked(picked))
        onPickedExercisesHandled()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(TemplateEditorEvent.ExercisesPickClosed)
    }

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onExit()
    }

    TemplateEditorScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onExit = onExit,
        onPickExercises = onPickExercises,
        modifier = modifier,
    )
}

/** SAVE, at the bottom of the screen and the full width of it. */
@Composable
private fun SaveBar(
    enabled: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onSave,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen),
        ) {
            Text(
                text = stringResource(R.string.template_editor_save),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** A saved plan, opened to be changed: reorder it, pair exercises up, price what a set should be. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TemplateEditorScreen(
    state: TemplateEditorUiState,
    onEvent: (TemplateEditorEvent) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    onPickExercises: (replacing: Boolean) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val message = state.message
    val messageText = message?.let { stringResource(it.labelRes()) }

    LaunchedEffect(message, messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            onEvent(TemplateEditorEvent.MessageShown)
        }
    }

    BackHandler(enabled = state.isDirty && !state.isSaving) {
        onEvent(TemplateEditorEvent.BackRequested)
    }

    val draftOrder = state.exercises.map(TemplateExerciseRow::key)
    var order by remember(draftOrder) { mutableStateOf(draftOrder) }

    val canReorder = state.isEditable && state.exercises.size > 1

    val reorder = rememberReorderState(
        itemCount = state.exercises.size,
        onMove = { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) } },
        onCommit = { onEvent(TemplateEditorEvent.ExercisesReordered(order)) },
        enabled = canReorder,
    )

    val exercises = order.mapNotNull { key -> state.exercises.firstOrNull { it.key == key } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (state.isNew) R.string.template_editor_new_title else R.string.template_editor_title,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.isDirty) onEvent(TemplateEditorEvent.BackRequested) else onExit()
                        },
                        enabled = !state.isSaving,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.template_editor_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (state.isEditorDrawn) {
                SaveBar(
                    enabled = state.canSave,
                    onSave = { onEvent(TemplateEditorEvent.SaveRequested) },
                )
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading -> Unit

            state.isMissing -> EmptyState(
                glyph = stringResource(R.string.sessions_templates_glyph),
                title = stringResource(R.string.template_editor_missing_title),
                description = stringResource(R.string.template_editor_missing_body),
                actionLabel = stringResource(R.string.template_editor_missing_action),
                action = onExit,
                modifier = Modifier.padding(innerPadding),
            )

            else -> TemplateEditorBody(
                state = state,
                exercises = exercises,
                reorder = reorder,
                canReorder = canReorder,
                onEvent = onEvent,
                onPickExercises = onPickExercises,
                contentPadding = innerPadding,
            )
        }
    }

    state.naming?.let { naming ->
        TemplateNameDialog(
            name = naming.name,
            onNameChange = { onEvent(TemplateEditorEvent.NameChanged(it)) },
            onConfirm = { onEvent(TemplateEditorEvent.NameConfirmed) },
            onDismiss = { onEvent(TemplateEditorEvent.NameEditCancelled) },
            title = stringResource(R.string.template_editor_name_title),
            confirmLabel = stringResource(R.string.template_editor_name_confirm),
            category = naming.category,
            onCategoryChange = { onEvent(TemplateEditorEvent.CategoryChanged(it)) },
            error = stringResource(R.string.template_editor_name_taken).takeIf { naming.nameTaken },
        )
    }

    if (state.confirmingDiscard) {
        DiscardTemplateEditsDialog(
            isNew = state.isNew,
            onConfirm = { onEvent(TemplateEditorEvent.DiscardConfirmed) },
            onDismiss = { onEvent(TemplateEditorEvent.DiscardDismissed) },
        )
    }
}

/** The plan itself. */
@Composable
private fun TemplateEditorBody(
    state: TemplateEditorUiState,
    exercises: List<TemplateExerciseRow>,
    reorder: ReorderState,
    canReorder: Boolean,
    onEvent: (TemplateEditorEvent) -> Unit,
    onPickExercises: (replacing: Boolean) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .reorderable(reorder),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + TitanTheme.spacing.section,
            start = TitanTheme.spacing.screen,
            end = TitanTheme.spacing.screen,
        ),
        verticalArrangement = Arrangement.spacedBy(
            if (reorder.isActive) TitanTheme.spacing.md else TitanTheme.spacing.lg,
        ),
    ) {
        if (!reorder.isActive) {
            item(key = HEADER_KEY) {
                TemplateHeader(state = state, onEvent = onEvent)
            }

            item(key = SECTION_KEY) {
                SectionHeading(text = stringResource(R.string.template_editor_exercises))
            }

            if (exercises.isEmpty()) {
                item(key = EMPTY_KEY) {
                    EmptyState(
                        title = stringResource(R.string.template_editor_empty_title),
                        description = stringResource(R.string.template_editor_empty_body),
                    )
                }
            }
        }

        exercises.forEachIndexed { index, row ->
            item(key = "exercise-${row.key}") {
                ReorderableItem(state = reorder, key = row.key, index = index) { isHeld ->
                    if (reorder.isActive) {
                        CollapsedReorderRow(
                            position = index,
                            name = row.exercise?.name
                                ?: stringResource(R.string.template_exercise_removed),
                            isHeld = isHeld,
                            supersetLabel = row.supersetLabel,
                        )
                    } else {
                        TemplateExerciseCard(
                            row = row,
                            position = index,
                            onSetFieldChange = { setKey, field, text ->
                                onEvent(
                                    TemplateEditorEvent.SetFieldChanged(row.key, setKey, field, text),
                                )
                            },
                            onSetTypeChange = { setKey, setType ->
                                onEvent(TemplateEditorEvent.SetTypeChanged(row.key, setKey, setType))
                            },
                            onSetAdd = { onEvent(TemplateEditorEvent.SetAdded(row.key)) },
                            onSetRemove = { setKey ->
                                onEvent(TemplateEditorEvent.SetRemoved(row.key, setKey))
                            },
                            onSwap = {
                                onEvent(TemplateEditorEvent.ExerciseSwapRequested(row.key))
                                onPickExercises(true)
                            },
                            onRemove = { onEvent(TemplateEditorEvent.ExerciseRemoved(row.key)) },
                            unitSystem = state.unitSystem,
                            enabled = state.isEditable,
                            isMovable = canReorder,
                        )
                    }
                }
            }

            val next = exercises.getOrNull(index + 1) ?: return@forEachIndexed
            if (reorder.isActive) return@forEachIndexed
            item(key = "join-${row.key}") {
                SupersetLink(
                    isLinked = row.isLinkedToNext,
                    groupLabel = row.supersetGroupName,
                    exerciseName = row.exercise?.name
                        ?: stringResource(R.string.template_exercise_removed),
                    nextExerciseName = next.exercise?.name
                        ?: stringResource(R.string.template_exercise_removed),
                    onClick = {
                        onEvent(
                            if (row.isLinkedToNext) {
                                TemplateEditorEvent.SupersetUnlinked(row.key)
                            } else {
                                TemplateEditorEvent.SupersetLinked(row.key)
                            },
                        )
                    },
                    enabled = state.isEditable,
                )
            }
        }

        if (!reorder.isActive) {
            item(key = ADD_KEY) {
                OutlinedButton(
                    onClick = {
                        onEvent(TemplateEditorEvent.ExercisesPickRequested)
                        onPickExercises(false)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.isEditable && !state.isPickingExercises,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                        Eyebrow(text = stringResource(R.string.template_editor_add_exercises))
                    }
                }
            }
        }
    }
}

/** The template's own row, which is also the way to rename it. */
@Composable
private fun TemplateHeader(
    state: TemplateEditorUiState,
    onEvent: (TemplateEditorEvent) -> Unit,
) {
    val summary = state.summary
    val untitled = stringResource(R.string.template_editor_untitled)

    TemplateRow(
        summary = if (state.name.isBlank()) {
            summary.copy(template = summary.template.copy(name = untitled))
        } else {
            summary
        },
        onClick = if (state.isEditable) {
            { onEvent(TemplateEditorEvent.NameEditRequested) }
        } else {
            null
        },
        trailing = {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

/** The sentence a message is shown as. */
private fun TemplateEditorMessage.labelRes(): Int =
    when (this) {
        TemplateEditorMessage.EXERCISES_UNAVAILABLE -> R.string.template_editor_exercises_unavailable
        TemplateEditorMessage.EXERCISE_UNAVAILABLE -> R.string.template_editor_exercise_unavailable
        TemplateEditorMessage.EDITOR_RESTARTED -> R.string.template_editor_restarted
        TemplateEditorMessage.SAVE_FAILED -> R.string.template_editor_save_failed
    }

private const val HEADER_KEY = "header"
private const val SECTION_KEY = "section"
private const val EMPTY_KEY = "empty"
private const val ADD_KEY = "add"

// Previews

/** Tall enough for the whole plan, with the save bar under it. */
private const val WHOLE_PLAN_HEIGHT_DP = 2400

@Preview(name = "Template editor", showBackground = true, heightDp = WHOLE_PLAN_HEIGHT_DP)
@Composable
fun TemplateEditorScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(state = previewState(), onEvent = {}, onExit = {})
    }
}

/** Every label at twice its size. */
@Preview(
    name = "Template editor - twice the font",
    showBackground = true,
    heightDp = WHOLE_PLAN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun TemplateEditorScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(state = previewState(), onEvent = {}, onExit = {})
    }
}

@Preview(name = "Template editor - dark", showBackground = true, heightDp = WHOLE_PLAN_HEIGHT_DP)
@Composable
fun TemplateEditorScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TemplateEditorScreen(state = previewState(), onEvent = {}, onExit = {})
    }
}

@Preview(name = "Template editor - edited", showBackground = true, heightDp = WHOLE_PLAN_HEIGHT_DP)
@Composable
fun TemplateEditorScreenEditedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(
            state = previewState().copy(
                isDirty = true,
                exercises = previewState().exercises.map { row ->
                    if (row.key != PREVIEW_REFUSED_KEY) return@map row
                    row.copy(
                        sets = row.sets.mapIndexed { index, set ->
                            if (index == 1) {
                                set.copy(reps = "0", errors = setOf(TemplateSetField.REPS))
                            } else {
                                set
                            }
                        },
                    )
                },
            ),
            onEvent = {},
            onExit = {},
        )
    }
}

@Preview(name = "Template editor - emptied out", showBackground = true, heightDp = 900)
@Composable
fun TemplateEditorScreenEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(
            state = previewState().copy(exercises = emptyList(), isDirty = true),
            onEvent = {},
            onExit = {},
        )
    }
}

/** Opened on nothing, with the dialog that asks what it is called already up over it. */
@Preview(name = "Template editor - new", showBackground = true, heightDp = 900)
@Composable
fun TemplateEditorScreenNewPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(
            state = TemplateEditorUiState(
                isNew = true,
                isLoading = false,
                naming = TemplateNamingDraft(name = ""),
            ),
            onEvent = {},
            onExit = {},
        )
    }
}

/** The same, with the dialog dismissed unanswered. */
@Preview(name = "Template editor - new, unnamed", showBackground = true, heightDp = 900)
@Composable
fun TemplateEditorScreenNewUnnamedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(
            state = TemplateEditorUiState(isNew = true, isLoading = false),
            onEvent = {},
            onExit = {},
        )
    }
}

@Preview(name = "Template editor - no such template", showBackground = true, heightDp = 900)
@Composable
fun TemplateEditorScreenMissingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateEditorScreen(
            state = TemplateEditorUiState(isLoading = false, isMissing = true),
            onEvent = {},
            onExit = {},
        )
    }
}

/** The row the "edited" preview shows refused. */
private const val PREVIEW_REFUSED_KEY = 1L

/** A push day with its last two exercises paired up. */
private fun previewState() =
    TemplateEditorUiState(
        name = "Push Day · Upper",
        category = TemplateCategory.STRENGTH,
        estimatedDuration = 52.minutes,
        isLoading = false,
        exercises = listOf(
            previewRow(
                key = 1L,
                name = "Bench press",
                sets = listOf(
                    previewSet(key = 1L, setType = SetType.WARMUP, weight = "40", reps = "12"),
                    previewSet(key = 2L, weight = "80", reps = "8"),
                    previewSet(key = 3L, weight = "80", reps = "8"),
                    previewSet(key = 4L, setType = SetType.DROP_SET, weight = "60", reps = "10"),
                ),
            ),
            previewRow(
                key = 2L,
                name = "Incline dumbbell press",
                sets = previewPlan(firstKey = 10L, count = 3, weight = "28", reps = "10"),
            ),
            previewRow(
                key = 3L,
                name = "Cable fly",
                sets = previewPlan(firstKey = 20L, count = 3, weight = "15", reps = "12"),
                supersetGroup = 0,
                supersetLabel = "A1",
                supersetGroupName = "A",
                isLinkedToNext = true,
            ),
            previewRow(
                key = 4L,
                name = "Tricep pushdown",
                sets = previewPlan(firstKey = 30L, count = 3, weight = "25", reps = "12"),
                supersetGroup = 0,
                supersetLabel = "A2",
                supersetGroupName = "A",
            ),
        ),
    )

/** [count] identical working sets, keyed from [firstKey]. */
private fun previewPlan(
    firstKey: Long,
    count: Int,
    weight: String,
    reps: String,
) = List(count) { previewSet(key = firstKey + it, weight = weight, reps = reps) }

private fun previewSet(
    key: Long,
    setType: SetType = SetType.NORMAL,
    weight: String = "",
    reps: String = "",
) = TemplateSetRow(key = key, setType = setType, weight = weight, reps = reps)

@Suppress("LongParameterList")
private fun previewRow(
    key: Long,
    name: String,
    sets: List<TemplateSetRow> = emptyList(),
    supersetGroup: Int? = null,
    supersetLabel: String? = null,
    supersetGroupName: String? = null,
    isLinkedToNext: Boolean = false,
) = TemplateExerciseRow(
    key = key,
    exerciseId = key,
    exercise = Exercise(id = key, name = name),
    sets = sets,
    supersetGroup = supersetGroup,
    supersetLabel = supersetLabel,
    supersetGroupName = supersetGroupName,
    isLinkedToNext = isLinkedToNext,
)
