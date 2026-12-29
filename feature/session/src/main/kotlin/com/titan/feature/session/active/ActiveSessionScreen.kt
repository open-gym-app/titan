@file:Suppress("TooManyFunctions")

package com.titan.feature.session.active

import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.MILLIGRAMS_PER_KILOGRAM
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionStats
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.SuggestionReason
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.ui.component.DiscardSessionDialog
import com.titan.core.ui.component.DockSet
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.NotificationPermissionPrompt
import com.titan.core.ui.component.PreviousSet
import com.titan.core.ui.component.ReorderState
import com.titan.core.ui.component.ReorderableItem
import com.titan.core.ui.component.RestExpiryAlert
import com.titan.core.ui.component.RestTimerDock
import com.titan.core.ui.component.RestTimerSheet
import com.titan.core.ui.component.SessionHeaderBar
import com.titan.core.ui.component.SessionNameDialog
import com.titan.core.ui.component.SessionProgress
import com.titan.core.ui.component.SessionStatChips
import com.titan.core.ui.component.SheetDragHandle
import com.titan.core.ui.component.SupersetLink
import com.titan.core.ui.component.clearFocusOnTap
import com.titan.core.ui.component.rememberReorderState
import com.titan.core.ui.component.reorderable
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatSet
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.active.component.CardioDetailsSheet
import com.titan.feature.session.active.component.CollapsedExerciseRow
import com.titan.feature.session.active.component.FinishSessionDialog
import com.titan.feature.session.active.component.MobilitySuggestionCard
import com.titan.feature.session.active.component.SessionExerciseCard
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The workout, wired to its ViewModel.
 *
 * @param onFinishSession the workout ended and should be recapped, with the session it produced.
 * @param onDiscardSession the workout was thrown away.
 * @param onLeave leave a page whose workout is not running.
 * @param onPickExercises push the exercise picker, saying which of the two questions it is being opened with:
 *   `replacing` for the swap on a card, which fills one slot.
 * @param pickedExerciseIds what the picker came back with, or null when it has not answered.
 * @param onPickedExercisesHandled the answer has been applied and should be forgotten.
 */
@Composable
fun ActiveSessionRoute(
    onFinishSession: (sessionId: Long) -> Unit,
    onDiscardSession: () -> Unit,
    onPickExercises: (replacing: Boolean) -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    pickedExerciseIds: List<Long>? = null,
    onPickedExercisesHandled: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    viewModel: ActiveSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clocks by viewModel.clocks.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(ActiveSessionEvent.ScreenShown) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onEvent(ActiveSessionEvent.ScreenHidden) }

    var swappingExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(pickedExerciseIds) {
        val picked = pickedExerciseIds ?: return@LaunchedEffect
        val target = swappingExerciseId
        val replacement = picked.firstOrNull()

        val ready = viewModel.uiState.first {
            it.isBusy || (!it.isAddingExercises && it.swappingExerciseId == null)
        }

        if (!ready.isBusy) {
            if (target != null && replacement != null) {
                viewModel.onEvent(ActiveSessionEvent.ExerciseSwapped(target, replacement))
            } else {
                viewModel.onEvent(ActiveSessionEvent.ExercisesPicked(picked))
            }
        }

        swappingExerciseId = null
        onPickedExercisesHandled()
    }

    LaunchedEffect(state.finishedSessionId) {
        state.finishedSessionId?.let(onFinishSession)
    }
    LaunchedEffect(state.isDiscarded) {
        if (state.isDiscarded) onDiscardSession()
    }

    NotificationPermissionPrompt(
        request = state.notificationPermissionRequest,
        onRequestShown = { viewModel.onEvent(ActiveSessionEvent.NotificationPermissionRequestShown) },
        onAnswered = { viewModel.onEvent(ActiveSessionEvent.NotificationPermissionAnswered) },
    )

    ActiveSessionScreen(
        state = state,
        clocks = { clocks },
        onEvent = { event ->
            when (event) {
                is ActiveSessionEvent.ExerciseSwapRequested ->
                    swappingExerciseId = event.sessionExerciseId

                ActiveSessionEvent.AddExercisesRequested -> swappingExerciseId = null

                else -> Unit
            }
            viewModel.onEvent(event)
        },
        onPickExercises = onPickExercises,
        onLeave = onLeave,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Log a set into any exercise, pair them up, end the workout.
 *
 * @param onLeave the missing page's back arrow.
 */
@Composable
@Suppress("CyclomaticComplexMethod")
fun ActiveSessionScreen(
    state: ActiveSessionUiState,
    onEvent: (ActiveSessionEvent) -> Unit,
    modifier: Modifier = Modifier,
    clocks: () -> SessionClocks = { SessionClocks() },
    onPickExercises: (replacing: Boolean) -> Unit = {},
    onLeave: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val inlineMessage = state.message?.takeIf { it == ActiveSessionMessage.NO_SETS_LOGGED }
    val transient = state.message?.takeUnless { it == ActiveSessionMessage.NO_SETS_LOGGED }
    val transientText = transient?.let { stringResource(it.labelRes()) }

    LaunchedEffect(transientText) {
        if (transientText == null) return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(transientText)
        onEvent(ActiveSessionEvent.MessageShown)
    }

    val deletedSetText = state.deletedSet?.let {
        stringResource(R.string.active_set_deleted, it.setNumber)
    }
    val undoLabel = stringResource(R.string.active_undo)

    LaunchedEffect(state.deletedSet?.id, state.isBusy) {
        if (deletedSetText == null) return@LaunchedEffect
        if (state.isBusy) {
            onEvent(ActiveSessionEvent.SetDeleteDismissed)
            return@LaunchedEffect
        }
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = deletedSetText,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Long,
        )
        onEvent(
            when (result) {
                SnackbarResult.ActionPerformed -> ActiveSessionEvent.SetDeleteUndone
                SnackbarResult.Dismissed -> ActiveSessionEvent.SetDeleteDismissed
            },
        )
    }

    val storedOrder = state.exercises.map(SessionExerciseRow::sessionExerciseId)
    var order by remember(storedOrder, state.refusedReorders) { mutableStateOf(storedOrder) }

    val canReorder = state.isEditable && !state.isReordering && state.exercises.size > 1

    val reorder = rememberReorderState(
        itemCount = state.exercises.size,
        onMove = { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) } },
        onCommit = { onEvent(ActiveSessionEvent.ExercisesReordered(order)) },
        enabled = canReorder,
    )

    val exercises = order.mapNotNull { id ->
        state.exercises.firstOrNull { it.sessionExerciseId == id }
    }

    val focusManager = LocalFocusManager.current

    val working = state.dockExercise

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clearFocusOnTap(focusManager),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (state.isMissing) {
                MissingSessionTopBar(onLeave = onLeave)
            } else {
                SessionHeaderBar(
                    name = state.header.title(),
                    elapsed = clocks().elapsed,
                    progress = state.header?.progress ?: SessionProgress(),
                    isPaused = state.isPaused,
                    enabled = !state.isBusy,
                    onPauseToggle = { onEvent(ActiveSessionEvent.PauseToggled) },
                    onFinish = { onEvent(ActiveSessionEvent.FinishRequested) },
                    onDiscard = { onEvent(ActiveSessionEvent.DiscardRequested) },
                    onNameClick = { onEvent(ActiveSessionEvent.NameEditRequested) },
                    onClockClick = { onEvent(ActiveSessionEvent.RestWindowRequested) },
                    canFinish = state.canFinish,
                )
            }
        },
        bottomBar = {
            if (state.header != null) {
                RestTimerDock(
                    state = clocks().rest,
                    onRestClick = { onEvent(ActiveSessionEvent.RestWindowRequested) },
                    nextSet = working?.let { row ->
                        DockSet(
                            label = stringResource(R.string.active_complete_set, row.nextSetNumber),
                            detail = row.exercise?.name ?: stringResource(R.string.active_exercise_removed),
                            enabled = state.isEditable && row.canLogEntry &&
                                state.swappingExerciseId != row.sessionExerciseId &&
                                row.sessionExerciseId !in state.loggingExerciseIds,
                        )
                    },
                    onValidateSet = { working?.let { onEvent(ActiveSessionEvent.SetLogged(it.sessionExerciseId)) } },
                    announces = !state.isRestSheetOpen,
                    enabled = !state.isBusy,
                )
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading -> Unit

            state.isMissing -> EmptyState(
                title = stringResource(R.string.active_missing_title),
                description = stringResource(R.string.active_missing_body),
                modifier = Modifier.padding(innerPadding),
            )

            else -> SessionBody(
                state = state,
                clocks = clocks,
                exercises = exercises,
                reorder = reorder,
                canReorder = canReorder,
                inlineMessage = inlineMessage,
                onEvent = onEvent,
                onPickExercises = onPickExercises,
                contentPadding = innerPadding,
            )
        }
    }

    state.nameDraft?.let { draft ->
        SessionNameDialog(
            name = draft,
            onNameChange = { onEvent(ActiveSessionEvent.NameChanged(it)) },
            onConfirm = { onEvent(ActiveSessionEvent.NameConfirmed) },
            onDismiss = { onEvent(ActiveSessionEvent.NameEditCancelled) },
            isSaving = state.isRenaming,
        )
    }

    RestAlert(rest = { clocks().rest })

    RestSheet(state = state, rest = { clocks().rest }, onEvent = onEvent)

    state.cardioDetails?.let { edit ->
        CardioDetailsSheet(
            edit = edit,
            setNumber = state.exercises
                .firstOrNull { it.sessionExerciseId == edit.sessionExerciseId }
                ?.sets?.indexOfFirst { it.id == edit.setId }
                ?.takeIf { it >= 0 }
                ?.let { it + 1 }
                ?: 1,
            onElevationChange = { onEvent(ActiveSessionEvent.CardioElevationChanged(it)) },
            onStepsChange = { onEvent(ActiveSessionEvent.CardioStepsChanged(it)) },
            onSave = { onEvent(ActiveSessionEvent.CardioDetailsSaved) },
            onDismiss = { onEvent(ActiveSessionEvent.CardioDetailsDismissed) },
        )
    }

    if (state.confirmingFinish) {
        val progress = state.header?.progress ?: SessionProgress()
        FinishSessionDialog(
            loggedSets = state.stats?.totalSets ?: 0,
            untouchedExercises = progress.total - progress.completed,
            onConfirm = { onEvent(ActiveSessionEvent.FinishConfirmed) },
            onDismiss = { onEvent(ActiveSessionEvent.FinishDismissed) },
            canConfirm = state.canFinish,
        )
    }

    if (state.confirmingDiscard) {
        DiscardSessionDialog(
            loggedSets = state.stats?.totalSets ?: 0,
            onConfirm = { onEvent(ActiveSessionEvent.DiscardConfirmed) },
            onDismiss = { onEvent(ActiveSessionEvent.DiscardDismissed) },
            isDiscarding = state.isDiscarding,
        )
    }
}

/** [RestExpiryAlert] over the countdown [rest] reads, in a scope of its own. */
@Composable
private fun RestAlert(rest: () -> RestTimerState) {
    RestExpiryAlert(state = rest())
}

/** The rest, over the workout it is a rest from. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun RestSheet(
    state: ActiveSessionUiState,
    rest: () -> RestTimerState,
    onEvent: (ActiveSessionEvent) -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)

    val isRestLive by remember(rest) {
        derivedStateOf { rest().let { it is RestTimerState.Running || it is RestTimerState.Paused } }
    }
    val isOpen = state.isRestSheetOpen && isRestLive

    var onScreen by remember { mutableStateOf(isOpen) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            onScreen = true
        } else if (onScreen) {
            runCatching { sheetState.hide() }
            onScreen = false
        }
    }

    if (!onScreen) return

    ModalBottomSheet(
        onDismissRequest = { onEvent(ActiveSessionEvent.RestSheetDismissed) },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { SheetDragHandle() },
    ) {
        RestTimerSheet(
            state = rest(),
            onAdjust = { onEvent(ActiveSessionEvent.RestAdjusted(it)) },
            onSkip = { onEvent(ActiveSessionEvent.RestSkipped) },
            onTogglePause = { onEvent(ActiveSessionEvent.RestPauseToggled) },
            nextSet = state.restTarget?.let { formatSet(it.weight, it.reps, it.duration, it.distance) },
        )
    }
}

@Composable
@Suppress("CyclomaticComplexMethod")
private fun SessionBody(
    state: ActiveSessionUiState,
    clocks: () -> SessionClocks,
    exercises: List<SessionExerciseRow>,
    reorder: ReorderState,
    canReorder: Boolean,
    inlineMessage: ActiveSessionMessage?,
    onEvent: (ActiveSessionEvent) -> Unit,
    onPickExercises: (replacing: Boolean) -> Unit,
    contentPadding: PaddingValues,
) {
    val enabled = state.isEditable

    val gap by animateDpAsState(
        targetValue = if (reorder.isActive) TitanTheme.spacing.md else TitanTheme.spacing.lg,
        label = "reorder gap",
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = contentPadding.calculateBottomPadding())
            .navigationBarsPadding()
            .reorderable(reorder),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + TitanTheme.spacing.screen,
            bottom = TitanTheme.spacing.section,
            start = TitanTheme.spacing.screen,
            end = TitanTheme.spacing.screen,
        ),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        if (!reorder.isActive) {
            state.stats?.let { stats ->
                item(key = "stats") {
                    SessionStatChips(
                        stats = stats,
                        showDuration = false,
                        announces = true,
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            if (inlineMessage != null) {
                item(key = "message") {
                    Text(
                        text = stringResource(inlineMessage.labelRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(),
                    )
                }
            }

            if (exercises.isEmpty()) {
                item(key = "no-exercises") {
                    EmptyState(
                        title = stringResource(R.string.active_no_exercises_title),
                        description = stringResource(R.string.active_no_exercises_body),
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        if (!reorder.isActive) {
            mobilityCard(
                card = state.warmup,
                kind = MobilityKind.WARMUP,
                enabled = enabled,
                onEvent = onEvent,
            )
        }

        exercises.forEachIndexed { index, row ->
            item(key = "exercise-${row.sessionExerciseId}") {
                val isHeldItem = reorder.heldKey == row.sessionExerciseId

                ReorderableItem(
                    state = reorder,
                    key = row.sessionExerciseId,
                    index = index,
                    modifier = Modifier.animateItem(
                        placementSpec = if (isHeldItem) null else REFLOW,
                    ),
                ) { isHeld ->
                    if (reorder.isActive) {
                        CollapsedExerciseRow(row = row, position = index, isHeld = isHeld)
                    } else {
                        SessionExerciseCard(
                            row = row,
                            position = index,
                            onEvent = onEvent,
                            isHoldTimed = state.timedExerciseId == row.sessionExerciseId,
                            isHoldTimedElsewhere = state.timedExerciseId
                                ?.let { it != row.sessionExerciseId } == true,
                            holdElapsed = { clocks().stopwatch },
                            onRemove = {
                                onEvent(ActiveSessionEvent.ExerciseRemoved(row.sessionExerciseId))
                            },
                            onSwap = {
                                onEvent(ActiveSessionEvent.ExerciseSwapRequested(row.sessionExerciseId))
                                onPickExercises(true)
                            },
                            togglingSetIds = state.togglingSetIds,
                            enabled = enabled && state.swappingExerciseId != row.sessionExerciseId,
                            isLogging = row.sessionExerciseId in state.loggingExerciseIds,
                            isMovable = canReorder,
                        )
                    }
                }
            }

            val next = exercises.getOrNull(index + 1) ?: return@forEachIndexed
            if (reorder.isActive) return@forEachIndexed
            item(key = "join-${row.sessionExerciseId}") {
                SupersetLink(
                    isLinked = row.isLinkedToNext,
                    groupLabel = row.supersetGroupName,
                    exerciseName = row.name(),
                    nextExerciseName = next.name(),
                    onClick = {
                        onEvent(
                            if (row.isLinkedToNext) {
                                ActiveSessionEvent.SupersetUnlinked(row.sessionExerciseId)
                            } else {
                                ActiveSessionEvent.SupersetLinked(row.sessionExerciseId)
                            },
                        )
                    },
                    enabled = enabled && !state.isRegrouping,
                    modifier = Modifier.animateItem(),
                )
            }
        }

        if (reorder.isActive) return@LazyColumn

        mobilityCard(
            card = state.cooldown,
            kind = MobilityKind.COOLDOWN,
            enabled = enabled,
            onEvent = onEvent,
        )

        item(key = "add-exercises") {
            OutlinedButton(
                onClick = {
                    onEvent(ActiveSessionEvent.AddExercisesRequested)
                    onPickExercises(false)
                },
                enabled = enabled && !state.isAddingExercises,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = TitanTheme.spacing.md)
                    .animateItem(),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.padding(end = TitanTheme.spacing.sm),
                )
                Text(
                    text = stringResource(R.string.active_add_exercises),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

/** One of the two suggestion cards as a list item, or nothing at all. */
private fun LazyListScope.mobilityCard(
    card: MobilityCard?,
    kind: MobilityKind,
    enabled: Boolean,
    onEvent: (ActiveSessionEvent) -> Unit,
) {
    card ?: return
    item(key = "mobility-$kind") {
        MobilitySuggestionCard(
            card = card,
            kind = kind,
            onExpand = { onEvent(ActiveSessionEvent.MobilityExpanded(kind, it)) },
            onAdd = { onEvent(ActiveSessionEvent.MobilityAccepted(kind)) },
            onDismiss = { onEvent(ActiveSessionEvent.MobilityDismissed(kind)) },
            enabled = enabled,
            modifier = Modifier.animateItem(),
        )
    }
}

/** How an exercise travels to the place the held one left. */
private val REFLOW = spring<IntOffset>(
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)

/** The session's title: what the user called it, or the day it happened. */
@Composable
private fun ActiveSessionHeader?.title(): String =
    when {
        this == null -> ""
        !name.isNullOrBlank() -> name
        else -> formatSessionDate(startedAt)
    }

/** What an exercise is called, for the places that have to say it in a sentence. */
@Composable
private fun SessionExerciseRow.name(): String = exercise?.name ?: stringResource(R.string.active_exercise_removed)

/** The words a message is said in. */
@StringRes
@Suppress("CyclomaticComplexMethod")
private fun ActiveSessionMessage.labelRes(): Int =
    when (this) {
        ActiveSessionMessage.NO_SETS_LOGGED -> R.string.active_error_no_sets
        ActiveSessionMessage.FINISH_FAILED -> R.string.active_error_finish
        ActiveSessionMessage.DISCARD_FAILED -> R.string.active_error_discard
        ActiveSessionMessage.SET_REJECTED -> R.string.active_error_set
        ActiveSessionMessage.PAUSE_FAILED -> R.string.active_error_pause
        ActiveSessionMessage.ADD_EXERCISES_FAILED -> R.string.active_error_add
        ActiveSessionMessage.EXERCISE_HAS_SETS -> R.string.active_error_exercise_has_sets
        ActiveSessionMessage.REMOVE_EXERCISE_FAILED -> R.string.active_error_remove
        ActiveSessionMessage.RENAME_FAILED -> R.string.active_error_rename
        ActiveSessionMessage.SUPERSET_FAILED -> R.string.active_error_superset
        ActiveSessionMessage.REORDER_FAILED -> R.string.active_error_reorder
        ActiveSessionMessage.SWAP_HAS_SETS -> R.string.active_error_swap_has_sets
        ActiveSessionMessage.SWAP_FAILED -> R.string.active_error_swap
        ActiveSessionMessage.SET_EDIT_REJECTED -> R.string.active_error_set_edit
        ActiveSessionMessage.DELETE_SET_FAILED -> R.string.active_error_delete_set
        ActiveSessionMessage.SET_COMPLETION_FAILED -> R.string.active_error_set_completion
        ActiveSessionMessage.RESTORE_SET_FAILED -> R.string.active_error_restore_set
        ActiveSessionMessage.SET_RESTORED_AT_END -> R.string.active_error_restored_at_end
        ActiveSessionMessage.RESTORE_FAILED -> R.string.active_error_restore
    }

// Previews

@Preview(name = "Active session", showBackground = true, heightDp = 1800)
@Composable
fun ActiveSessionScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(state = previewState(), onEvent = {}, clocks = ::previewClocks)
    }
}

/** Every label at twice its size. */
@Preview(name = "Active session - twice the font", showBackground = true, heightDp = 3000, fontScale = 2f)
@Composable
fun ActiveSessionScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(state = previewState(), onEvent = {}, clocks = ::previewClocks)
    }
}

@Preview(name = "Active session, dark", showBackground = true)
@Composable
fun ActiveSessionScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ActiveSessionScreen(state = previewState(), onEvent = {}, clocks = ::previewClocks)
    }
}

@Preview(name = "Active session - refused finish", showBackground = true)
@Composable
fun ActiveSessionScreenNoSetsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(
            state = previewState().copy(
                exercises = previewState().exercises.map { it.copy(sets = emptyList()) },
                stats = SessionStats(
                    totalSets = 0,
                    totalVolume = 0,
                    durationSeconds = 62,
                    exerciseBreakdown = emptyList(),
                ),
                message = ActiveSessionMessage.NO_SETS_LOGGED,
            ),
            onEvent = {},
            clocks = ::previewClocks,
        )
    }
}

@Preview(name = "Active session - correcting a set", showBackground = true, heightDp = 1000)
@Composable
fun ActiveSessionScreenEditingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        val base = previewState()
        ActiveSessionScreen(
            state = base.copy(
                exercises = base.exercises.map { row ->
                    if (row.sessionExerciseId != 1L) {
                        row
                    } else {
                        row.copy(
                            sets = row.sets.mapIndexed { index, set ->
                                if (index == 1) {
                                    set.copy(entry = set.entry.copy(weight = "72.5"))
                                } else {
                                    set
                                }
                            },
                        )
                    }
                },
            ),
            onEvent = {},
            clocks = ::previewClocks,
        )
    }
}

@Preview(name = "Active session - resting", showBackground = true)
@Composable
fun ActiveSessionScreenRestingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(
            state = previewState().copy(restTarget = RestTarget(weight = 80_000_000L, reps = 5)),
            onEvent = {},
            clocks = {
                previewClocks().copy(rest = RestTimerState.Running(remaining = 83.seconds, total = 120.seconds))
            },
        )
    }
}

/** The two suggestion cards in place: the warm-up over the workout, the cool-down under it. */
@Preview(name = "Active session - with suggestions", showBackground = true, heightDp = 2400)
@Composable
fun ActiveSessionScreenSuggestionsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(
            state = previewState().copy(
                warmup = MobilityCard(
                    movements = listOf(
                        MobilityMovement(exerciseId = 10L, name = "Arm circles"),
                        MobilityMovement(exerciseId = 11L, name = "Band pull-apart"),
                    ),
                    rampUp = listOf(
                        PlannedSet(setType = SetType.WARMUP, reps = 5, weight = 40_000_000L),
                        PlannedSet(setType = SetType.WARMUP, reps = 3, weight = 60_000_000L),
                    ),
                    rampUpExerciseName = "Bench press",
                ),
                cooldown = MobilityCard(
                    movements = listOf(
                        MobilityMovement(exerciseId = 20L, name = "Standing chest stretch"),
                        MobilityMovement(exerciseId = 21L, name = "Overhead triceps stretch"),
                    ),
                    isExpanded = false,
                ),
            ),
            onEvent = {},
            clocks = ::previewClocks,
        )
    }
}

@Preview(name = "Active session - paused", showBackground = true)
@Composable
fun ActiveSessionScreenPausedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(state = previewState().copy(isPaused = true), onEvent = {}, clocks = ::previewClocks)
    }
}

/**
 * A workout of timed exercises: a plank one hold in, with the stopwatch under the hold being typed, and a run not
 * started yet.
 */
@Preview(name = "Active session - a hold and a run", showBackground = true, heightDp = 1000)
@Composable
fun ActiveSessionScreenTimedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ActiveSessionScreen(state = previewTimedState(), onEvent = {}, clocks = ::previewClocks)
    }
}

/** The same workout with the plank being held: the stopwatch reading, and its stop control. */
@Preview(name = "Active session - timing a hold, dark", showBackground = true, heightDp = 1000)
@Composable
fun ActiveSessionScreenTimingDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ActiveSessionScreen(
            state = previewTimedState().copy(timedExerciseId = 5L),
            onEvent = {},
            clocks = { previewClocks().copy(stopwatch = 47.seconds) },
        )
    }
}

/** The bar over a page whose workout is not running: a way back, and nothing else. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MissingSessionTopBar(onLeave: () -> Unit) {
    Column {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = onLeave) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.active_missing_leave),
                    )
                }
            },
            title = {},
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** What the header's clock reads in every preview. */
private fun previewClocks() = SessionClocks(elapsed = 23.minutes + 14.seconds)

/** A push day, three exercises in, with its two accessories run as a superset. */
private fun previewState(): ActiveSessionUiState =
    ActiveSessionUiState(
        header = ActiveSessionHeader(
            name = "Push day · Upper",
            startedAt = 1_700_000_000_000L,
            progress = SessionProgress.of(completed = 2, total = 4),
        ),
        stats = SessionStats(
            totalSets = 5,
            totalVolume = 2_800_000_000L,
            durationSeconds = 1_394,
            exerciseBreakdown = emptyList(),
        ),
        exercises = previewExercises(),
        isLoading = false,
    )

/** A core and conditioning day: a plank with one hold logged, and a run. */
private fun previewTimedState(): ActiveSessionUiState =
    previewState().copy(
        header = ActiveSessionHeader(
            name = "Core · Cardio",
            startedAt = 1_700_000_000_000L,
            progress = SessionProgress.of(completed = 1, total = 2),
        ),
        stats = SessionStats(
            totalSets = 1,
            totalVolume = 0,
            durationSeconds = 1_394,
            exerciseBreakdown = emptyList(),
            timedSeconds = 75,
        ),
        exercises = listOf(
            SessionExerciseRow(
                sessionExerciseId = 5L,
                position = 0,
                exercise = Exercise(id = 5L, name = "Plank", type = ExerciseType.ISOMETRIC),
                sets = listOf(
                    LoggedSet(
                        id = 501L,
                        entry = SetEntry(duration = "1:15"),
                        isCompleted = true,
                        previous = PreviousSet(weight = null, reps = null, duration = 60),
                    ),
                ),
                entryPrevious = PreviousSet(weight = null, reps = null, duration = 60),
                hasHistory = true,
            ),
            SessionExerciseRow(
                sessionExerciseId = 6L,
                position = 1,
                exercise = Exercise(id = 6L, name = "Running, Treadmill", type = ExerciseType.ENDURANCE),
                entry = SetEntry(distance = "5", duration = "27:30"),
                entryPrevious = PreviousSet(weight = null, reps = null, duration = 1_710, distance = 500_000),
                hasHistory = true,
            ),
        ),
    )

/** The four exercises the previews are drawn from, one per state of a card. */
private fun previewExercises(): List<SessionExerciseRow> =
    listOf(
        previewBench(),
        previewIncline(),
        SessionExerciseRow(
            sessionExerciseId = 3L,
            position = 2,
            exercise = Exercise(id = 3L, name = "Cable fly"),
            supersetLabel = "A1",
            supersetGroupName = "A",
            isLinkedToNext = true,
        ),
        SessionExerciseRow(
            sessionExerciseId = 4L,
            position = 3,
            exercise = Exercise(id = 4L, name = "Tricep pushdown"),
            supersetLabel = "A2",
            supersetGroupName = "A",
            entryPrevious = previously(weightKg = 30.0, reps = 15),
            hasHistory = true,
            target = previewTarget(
                weightKg = 32.5,
                reps = 3,
                reason = SuggestionReason.INCREASE,
                previousWeightKg = 30.0,
                basis = listOf(previously(weightKg = 30.0, reps = 15)),
            ),
        ),
    )

/** Three sets in, with last week's numbers against every row of it and against the next one. */
private fun previewBench() =
    SessionExerciseRow(
        sessionExerciseId = 1L,
        position = 0,
        exercise = Exercise(id = 1L, name = "Bench press"),
        sets = listOf(
            previewSet(
                number = 1,
                weight = "60",
                reps = 10,
                rpe = 60,
                previous = previously(weightKg = 60.0, reps = 10),
            ),
            previewSet(
                number = 2,
                weight = "70",
                reps = 8,
                rpe = 75,
                previous = previously(weightKg = 70.0, reps = 8),
            ),
            previewSet(
                number = 3,
                weight = "75",
                reps = 6,
                rpe = 85,
                previous = previously(weightKg = 72.5, reps = 6),
            ),
        ),
        entryPrevious = previously(weightKg = 80.0, reps = 5),
        hasHistory = true,
        target = previewTarget(
            weightKg = 80.0,
            reps = 6,
            reason = SuggestionReason.ADD_REP,
            previousWeightKg = 80.0,
            basis = listOf(
                previously(weightKg = 60.0, reps = 10),
                previously(weightKg = 70.0, reps = 8),
                previously(weightKg = 72.5, reps = 6),
                previously(weightKg = 80.0, reps = 5),
            ),
        ),
        record = PersonalRecord(
            id = 1L,
            exerciseId = 1L,
            workoutSetId = 3L,
            type = PrType.MAX_WEIGHT,
            weight = (92 * MILLIGRAMS_PER_KILOGRAM).toLong(),
            achievedAt = 1_699_000_000_000L,
        ),
    )

/** Two sets today against one last time, and mid-set. */
private fun previewIncline() =
    SessionExerciseRow(
        sessionExerciseId = 2L,
        position = 1,
        exercise = Exercise(id = 2L, name = "Incline dumbbell press"),
        sets = listOf(
            previewSet(
                number = 1,
                weight = "26",
                reps = 12,
                rpe = 70,
                sessionExerciseId = 2L,
                previous = previously(weightKg = 24.0, reps = 12),
            ),
            previewSet(number = 2, weight = "28", reps = 10, rpe = 80, sessionExerciseId = 2L),
        ),
        entry = SetEntry(weight = "30", reps = "8", rpe = 90, setType = SetType.NORMAL),
        hasHistory = true,
    )

/** A logged set as the row it is drawn in: the values already in the fields. */
private fun previewSet(
    number: Int,
    weight: String,
    reps: Int,
    rpe: Int,
    sessionExerciseId: Long = 1L,
    previous: PreviousSet? = null,
) = LoggedSet(
    id = number.toLong() + sessionExerciseId * 100,
    entry = SetEntry(weight = weight, reps = reps.toString(), rpe = rpe),
    isCompleted = true,
    previous = previous,
)

/** Last week's set. */
private fun previously(
    weightKg: Double,
    reps: Int,
) = PreviousSet(weight = (weightKg * MILLIGRAMS_PER_KILOGRAM).toLong(), reps = reps)

/** A target as the engine writes it. */
private fun previewTarget(
    weightKg: Double?,
    reps: Int,
    reason: SuggestionReason,
    previousWeightKg: Double?,
    basis: List<PreviousSet>,
) = LoadSuggestion(
    weight = weightKg?.let { (it * MILLIGRAMS_PER_KILOGRAM).toLong() },
    reps = reps,
    reason = reason,
    previousWeight = previousWeightKg?.let { (it * MILLIGRAMS_PER_KILOGRAM).toLong() },
    basis = PastPerformance(
        basis.mapIndexed { index, set ->
            WorkoutSet(
                sessionExerciseId = 1L,
                setNumber = index + 1,
                reps = set.reps,
                weight = set.weight,
                isCompleted = true,
                completedAt = 0,
                createdAt = 0,
                updatedAt = 0,
            )
        },
    ),
)
