package com.titan.feature.session.newsession

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.ExerciseListItem
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.SessionNameDialog
import com.titan.core.ui.component.TemplateRow
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.format.formatAsEstimate
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.navigation.NO_TEMPLATE
import com.titan.feature.session.newsession.component.ResumeSessionDialog
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * The new-session flow, wired to its ViewModel.
 *
 * @param onCancel the user left without starting anything.
 * @param onSessionOpened the workout should open.
 * @param onPickExercises open the exercise picker.
 * @param templateId a template the flow was opened on, or [com.titan.feature.session.navigation.NO_TEMPLATE].
 * @param pickExercises open the picker as soon as the screen appears, for a flow opened as "start an empty session".
 * @param pickedExerciseIds the picker's answer on the way back, or null when it has not answered.
 */
@Composable
fun NewSessionRoute(
    onCancel: () -> Unit,
    onSessionOpened: (sessionId: Long) -> Unit,
    onPickExercises: () -> Unit,
    modifier: Modifier = Modifier,
    templateId: Long = NO_TEMPLATE,
    pickExercises: Boolean = false,
    pickedExerciseIds: List<Long>? = null,
    onPickedExercisesHandled: () -> Unit = {},
    viewModel: NewSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var entryPending by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (!entryPending) return@LaunchedEffect
        entryPending = false

        when {
            templateId != NO_TEMPLATE ->
                viewModel.onEvent(NewSessionEvent.TemplateSelected(templateId))

            pickExercises -> {
                viewModel.onEvent(NewSessionEvent.ExerciseSelectionOpened)
                onPickExercises()
            }
        }
    }

    LaunchedEffect(pickedExerciseIds) {
        if (pickedExerciseIds != null) {
            viewModel.onEvent(NewSessionEvent.ExercisesSelected(pickedExerciseIds))
            onPickedExercisesHandled()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(NewSessionEvent.ExerciseSelectionClosed)
    }

    LaunchedEffect(state.openSessionId) {
        state.openSessionId?.let(onSessionOpened)
    }

    BackHandler(enabled = state.step is NewSessionStep.ReadyToStart) {
        viewModel.onEvent(NewSessionEvent.PlanDiscarded)
    }

    NewSessionScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onCancel = onCancel,
        onPickExercises = onPickExercises,
        modifier = modifier,
    )
}

/**
 * Choose what to train: start blank, or start from something saved.
 *
 * @param onPickExercises open the picker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSessionScreen(
    state: NewSessionUiState,
    onEvent: (NewSessionEvent) -> Unit,
    onCancel: () -> Unit,
    onPickExercises: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val step = state.step
    state.nameDraft?.let { draft ->
        SessionNameDialog(
            name = draft,
            onNameChange = { onEvent(NewSessionEvent.NameChanged(it)) },
            onConfirm = { onEvent(NewSessionEvent.NameConfirmed) },
            onDismiss = { onEvent(NewSessionEvent.NameEditCancelled) },
        )
    }

    state.runningWorkout?.let { running ->
        ResumeSessionDialog(
            workout = running,
            onConfirm = { onEvent(NewSessionEvent.ResumeRequested) },
            onDiscard = { onEvent(NewSessionEvent.RunningSessionDiscarded) },
            onDismiss = { onEvent(NewSessionEvent.ResumeDismissed) },
            isBusy = state.isStarting,
        )
    }

    val message = state.message?.let { stringResource(it.labelRes()) }

    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(NewSessionEvent.MessageShown)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NewSessionTopBar(
                reviewing = step is NewSessionStep.ReadyToStart,
                onBack = {
                    if (step is NewSessionStep.ReadyToStart) {
                        onEvent(NewSessionEvent.PlanDiscarded)
                    } else {
                        onCancel()
                    }
                },
            )
        },
        bottomBar = {
            if (step is NewSessionStep.ReadyToStart) {
                StartBar(
                    enabled = step.canStart && !state.isStarting,
                    onStart = { onEvent(NewSessionEvent.SessionStartRequested) },
                )
            }
        },
    ) { innerPadding ->
        when (step) {
            is NewSessionStep.ReadyToStart -> ReadyToStartList(
                onRename = { onEvent(NewSessionEvent.NameEditRequested) },
                step = step,
                onRemove = { index -> onEvent(NewSessionEvent.ExerciseRemoved(index)) },
                contentPadding = innerPadding,
            )

            NewSessionStep.TemplateSelection, NewSessionStep.ExerciseSelection -> TemplateList(
                state = state,
                pickingExercises = step is NewSessionStep.ExerciseSelection,
                onPickExercises = {
                    onEvent(NewSessionEvent.ExerciseSelectionOpened)
                    onPickExercises()
                },
                onTemplateClick = { id -> onEvent(NewSessionEvent.TemplateSelected(id)) },
                contentPadding = innerPadding,
            )
        }
    }
}

/** The flow's own bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewSessionTopBar(
    reviewing: Boolean,
    onBack: () -> Unit,
) {
    Column {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(
                            if (reviewing) R.string.new_session_back_to_list else R.string.new_session_leave,
                        ),
                    )
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.new_session_title),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

/** The quick-start action over the saved templates. */
@Composable
private fun TemplateList(
    state: NewSessionUiState,
    pickingExercises: Boolean,
    onPickExercises: () -> Unit,
    onTemplateClick: (templateId: Long) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item {
            Column(
                modifier = Modifier.padding(
                    horizontal = TitanTheme.spacing.screen,
                    vertical = TitanTheme.spacing.xxl,
                ),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                SectionHeading(text = stringResource(R.string.new_session_quick_start))
                EmptySessionAction(enabled = !pickingExercises, onClick = onPickExercises)
            }
        }

        if (state.isLoading) return@LazyColumn

        if (state.templates.isEmpty()) {
            item { NoTemplates(onPickExercises = onPickExercises) }
            return@LazyColumn
        }

        item {
            SectionHeading(
                text = stringResource(R.string.new_session_templates),
                trailing = {
                    Eyebrow(
                        text = pluralStringResource(
                            R.plurals.new_session_template_count,
                            state.templates.size,
                            state.templates.size,
                        ),
                    )
                },
                modifier = Modifier.padding(
                    start = TitanTheme.spacing.screen,
                    end = TitanTheme.spacing.screen,
                    bottom = TitanTheme.spacing.md,
                ),
            )
        }

        itemsIndexed(state.templates, key = { _, summary -> summary.template.id }) { index, summary ->
            if (index > 0) HairlineDivider()
            TemplateRow(summary = summary, onClick = { onTemplateClick(summary.template.id) })
        }
    }
}

/** The accent-filled quick start. */
@Composable
private fun EmptySessionAction(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(TitanTheme.spacing.xxl),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(imageVector = Icons.Outlined.Add, contentDescription = null)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = TitanTheme.spacing.lg),
        ) {
            Text(
                text = stringResource(R.string.new_session_empty),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.new_session_empty_hint),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** What the screen says before the user has ever saved a template. */
@Composable
private fun NoTemplates(onPickExercises: () -> Unit) {
    EmptyState(
        glyph = "▤",
        title = stringResource(R.string.new_session_no_templates_title),
        description = stringResource(R.string.new_session_no_templates_body),
        actionLabel = stringResource(R.string.new_session_empty),
        action = onPickExercises,
    )
}

/** The review panel: the workout as it will be started. */
@Composable
private fun ReadyToStartList(
    onRename: () -> Unit,
    step: NewSessionStep.ReadyToStart,
    onRemove: (index: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item { ReadyToStartHeader(step = step, onRename = onRename) }

        itemsIndexed(step.exercises) { index, row ->
            if (index > 0) HairlineDivider()
            ExerciseListItem(
                exercise = row.exercise,
                muscleGroups = row.muscleGroups,
                lastPerformed = "",
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                    ) {
                        if (row.supersetLabel != null) {
                            TitanBadge(
                                text = stringResource(R.string.new_session_superset, row.supersetLabel),
                            )
                        }
                        IconButton(onClick = { onRemove(index) }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(
                                    R.string.new_session_remove,
                                    row.exercise.name,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        }
    }
}

/** What the session will be called, and what it costs. */
@Composable
private fun ReadyToStartHeader(
    step: NewSessionStep.ReadyToStart,
    onRename: () -> Unit,
) {
    val count = pluralStringResource(
        R.plurals.new_session_exercise_count,
        step.exercises.size,
        step.exercises.size,
    )

    Column(
        modifier = Modifier.padding(
            horizontal = TitanTheme.spacing.screen,
            vertical = TitanTheme.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Eyebrow(
            text = stringResource(R.string.new_session_ready),
            color = MaterialTheme.colorScheme.primary,
        )
        val rename = stringResource(R.string.new_session_rename)
        Box(
            modifier = Modifier
                .heightIn(min = MIN_TOUCH_TARGET)
                .widthIn(min = MIN_TOUCH_TARGET)
                .clickable(onClick = onRename)
                .semantics { onClick(label = rename, action = null) },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = step.name ?: stringResource(R.string.new_session_unnamed),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = when (val estimate = step.estimatedDuration) {
                null -> count

                else -> stringResource(
                    R.string.new_session_ready_meta,
                    count,
                    estimate.formatAsEstimate(),
                )
            },
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The one button that writes anything on this screen. */
@Composable
private fun StartBar(
    enabled: Boolean,
    onStart: () -> Unit,
) {
    Column(modifier = Modifier.navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onStart,
            enabled = enabled,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen),
        ) {
            Text(
                text = stringResource(R.string.new_session_start),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** The sentence a message is shown as. */
private fun NewSessionMessage.labelRes(): Int =
    when (this) {
        NewSessionMessage.START_FAILED -> R.string.new_session_error_start_failed
        NewSessionMessage.DISCARD_FAILED -> R.string.new_session_error_discard
        NewSessionMessage.TEMPLATE_UNAVAILABLE -> R.string.new_session_error_template
        NewSessionMessage.EXERCISES_UNAVAILABLE -> R.string.new_session_error_exercises_missing
    }

// Previews

@Preview(name = "New session", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun NewSessionScreenPreview() {
    PreviewScreen(NewSessionUiState(templates = previewTemplates(), isLoading = false))
}

/** Every label at twice its size. */
@Preview(
    name = "New session - twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun NewSessionScreenLargeFontPreview() {
    PreviewScreen(NewSessionUiState(templates = previewTemplates(), isLoading = false))
}

@Preview(name = "New session - dark", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun NewSessionScreenDarkPreview() {
    PreviewScreen(
        state = NewSessionUiState(templates = previewTemplates(), isLoading = false),
        theme = ThemePreference.DARK,
    )
}

@Preview(name = "New session - no templates", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun NewSessionScreenEmptyPreview() {
    PreviewScreen(NewSessionUiState(isLoading = false))
}

@Preview(name = "New session - ready from a template", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun NewSessionScreenReadyPreview() {
    PreviewScreen(
        NewSessionUiState(
            templates = previewTemplates(),
            isLoading = false,
            step = NewSessionStep.ReadyToStart(
                name = "Push Day · Upper",
                estimatedDuration = 55.minutes,
                exercises = listOf(
                    previewRow("Barbell bench press"),
                    previewRow("Incline dumbbell press", supersetLabel = "A1"),
                    previewRow("Cable fly", supersetLabel = "A2"),
                    previewRow("Overhead press"),
                    previewRow("Triceps pushdown"),
                ),
            ),
        ),
    )
}

@Preview(name = "New session - ready from scratch", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun NewSessionScreenReadyEmptyStartPreview() {
    PreviewScreen(
        NewSessionUiState(
            isLoading = false,
            step = NewSessionStep.ReadyToStart(
                name = null,
                estimatedDuration = null,
                exercises = listOf(previewRow("Back squat"), previewRow("Romanian deadlift")),
            ),
        ),
    )
}

@Composable
private fun PreviewScreen(
    state: NewSessionUiState,
    theme: ThemePreference = ThemePreference.LIGHT,
) {
    TitanTheme(theme = theme) {
        NewSessionScreen(state = state, onEvent = {}, onCancel = {}, onPickExercises = {})
    }
}

private fun previewTemplates(): List<TemplateSummary> =
    listOf(
        previewTemplate(
            id = 1L,
            name = "Push Day · Upper",
            exerciseCount = 8,
            duration = 55.minutes,
            category = TemplateCategory.STRENGTH,
        ),
        previewTemplate(
            id = 2L,
            name = "Pull Day",
            exerciseCount = 7,
            duration = 50.minutes,
            category = TemplateCategory.STRENGTH,
        ),
        previewTemplate(
            id = 3L,
            name = "Leg Day · Heavy",
            exerciseCount = 6,
            duration = 62.minutes,
            category = TemplateCategory.HYPERTROPHY,
        ),
        previewTemplate(
            id = 4L,
            name = "Full Body Beginner",
            exerciseCount = 5,
            duration = 40.minutes,
            category = TemplateCategory.GENERAL,
        ),
        previewTemplate(
            id = 5L,
            name = "HIIT Cardio",
            exerciseCount = 3,
            duration = 28.minutes,
            category = TemplateCategory.ENDURANCE,
        ),
    )

private fun previewTemplate(
    id: Long,
    name: String,
    exerciseCount: Int,
    duration: Duration,
    category: TemplateCategory,
) = TemplateSummary(
    template = WorkoutTemplate(id = id, name = name, category = category),
    exerciseCount = exerciseCount,
    estimatedDuration = duration,
)

private fun previewRow(
    name: String,
    supersetLabel: String? = null,
) = PlannedExerciseRow(
    exercise = Exercise(id = name.hashCode().toLong(), name = name),
    supersetLabel = supersetLabel,
)

/** A `@Preview` renders at the device's height and silently clips a screen with a pinned bar at the bottom. */
private const val FULL_SCREEN_HEIGHT_DP = 720
