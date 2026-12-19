package com.titan.feature.session.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.DeleteSessionDialog
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.NotesCard
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.SessionNameDialog
import com.titan.core.ui.component.SessionStatGrid
import com.titan.core.ui.component.TemplateNameDialog
import com.titan.core.ui.format.formatAsClock
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.component.AchievementsUnlockedCard
import com.titan.feature.session.summary.component.EffortCard
import com.titan.feature.session.summary.component.ExerciseBreakdownCard
import com.titan.feature.session.summary.component.NewRecordsCard
import com.titan.feature.session.summary.component.SessionMusclesCard
import com.titan.feature.session.summary.component.StreakSavedCard
import com.titan.feature.session.summary.component.SummaryQuestsCard
import com.titan.feature.session.summary.component.XpCelebrationCard
import kotlin.time.Duration.Companion.seconds

/**
 * The session recap, wired to its ViewModel.
 *
 * @param onExit the way off this screen.
 */
@Composable
fun SessionSummaryRoute(
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SessionSummaryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(SessionSummaryEvent.ScreenShown) }

    SessionSummaryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onExit = onExit,
        modifier = modifier,
    )
}

/**
 * What the workout amounted to.
 *
 * @param onExit the way off the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSummaryScreen(
    state: SessionSummaryUiState,
    onEvent: (SessionSummaryEvent) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val message = state.message?.let { stringResource(it.labelRes()) }

    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(SessionSummaryEvent.MessageShown)
        }
    }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onExit()
    }

    val header = state.header
    if (state.isConfirmingDelete && header != null) {
        DeleteSessionDialog(
            title = header.name ?: stringResource(R.string.summary_unnamed),
            isImported = header.isImported,
            isDeleting = state.isDeleting,
            onConfirm = { onEvent(SessionSummaryEvent.DeleteConfirmed) },
            onDismiss = { onEvent(SessionSummaryEvent.DeleteDismissed) },
        )
    }

    state.nameDraft?.let { draft ->
        SessionNameDialog(
            name = draft,
            onNameChange = { onEvent(SessionSummaryEvent.NameChanged(it)) },
            onConfirm = { onEvent(SessionSummaryEvent.NameConfirmed) },
            onDismiss = { onEvent(SessionSummaryEvent.NameEditCancelled) },
            isSaving = state.isSavingName,
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SummaryTopBar(
                mode = state.mode,
                onBack = onExit,
                onDelete = { onEvent(SessionSummaryEvent.DeleteRequested) }
                    .takeIf { header != null && !state.isDeleted },
            )
        },
        bottomBar = {
            if (state.notesDraft == null) {
                SummaryActionBar(
                    showSaveAsTemplate = state.canSaveAsTemplate,
                    canSaveAsTemplate = !state.isSavingTemplate,
                    showDone = state.mode == SessionSummaryMode.JUST_FINISHED,
                    onSaveAsTemplate = { onEvent(SessionSummaryEvent.SaveAsTemplateRequested) },
                    onDone = onExit,
                )
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading || state.isLeaving -> Unit
            state.isMissing -> MissingSession(contentPadding = innerPadding)
            else -> SummaryContent(state = state, onEvent = onEvent, contentPadding = innerPadding)
        }
    }

    if (state.templateName != null) {
        TemplateNameDialog(
            name = state.templateName,
            onNameChange = { onEvent(SessionSummaryEvent.TemplateNameChanged(it)) },
            onConfirm = { onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed) },
            onDismiss = { onEvent(SessionSummaryEvent.SaveAsTemplateDismissed) },
            title = stringResource(R.string.summary_template_title),
            confirmLabel = stringResource(R.string.summary_template_save),
            category = state.templateCategory,
            onCategoryChange = { onEvent(SessionSummaryEvent.TemplateCategoryChanged(it)) },
            body = stringResource(R.string.summary_template_body),
            error = stringResource(R.string.summary_template_name_taken)
                .takeIf { state.templateNameTaken },
            isSaving = state.isSavingTemplate,
        )
    }
}

/**
 * Whether the screen is on its way out after the session's delete: marked deleted, or still waiting on the delete's
 * answer with the read already emptied by its commit.
 */
private val SessionSummaryUiState.isLeaving: Boolean
    get() = isDeleted || (isDeleting && isMissing)

/**
 * The bar: a back arrow in the historical mode, and the session's delete in both.
 *
 * @param onDelete raises the delete confirmation, or null for no delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummaryTopBar(
    mode: SessionSummaryMode,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    TopAppBar(
        title = {},
        navigationIcon = {
            if (mode == SessionSummaryMode.HISTORICAL) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.summary_back),
                    )
                }
            }
        },
        actions = {
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(com.titan.core.ui.R.string.delete_session_action),
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/** The recap itself: a header, then a section per thing the session amounted to. */
@Composable
private fun SummaryContent(
    state: SessionSummaryUiState,
    onEvent: (SessionSummaryEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val header = state.header ?: return
    val stats = state.stats ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = SECTION_HEADER) {
            SummaryHeaderBlock(
                mode = state.mode,
                header = header,
                durationSeconds = stats.durationSeconds,
                onRename = { onEvent(SessionSummaryEvent.NameEditRequested) },
            )
        }

        item(key = SECTION_STATS) {
            SummarySection {
                SessionStatGrid(
                    stats = stats,
                    modifier = Modifier.fillMaxWidth(),
                    musclesWorked = state.musclesWorked,
                )
            }
        }

        val celebration = state.celebration
        if (celebration != null) {
            item(key = SECTION_CELEBRATION) {
                SummarySection {
                    Section(title = stringResource(R.string.summary_xp_earned)) {
                        XpCelebrationCard(celebration = celebration)
                    }
                }
            }

            if (celebration.quests.isNotEmpty()) {
                item(key = SECTION_QUESTS) {
                    SummarySection {
                        Section(title = stringResource(R.string.summary_quests)) {
                            SummaryQuestsCard(quests = celebration.quests)
                        }
                    }
                }
            }

            if (celebration.achievements.isNotEmpty()) {
                item(key = SECTION_ACHIEVEMENTS) {
                    SummarySection {
                        Section(title = stringResource(R.string.summary_achievements)) {
                            AchievementsUnlockedCard(achievements = celebration.achievements)
                        }
                    }
                }
            }
        }

        val streakSave = state.streakSave
        if (streakSave != null) {
            item(key = SECTION_STREAK) {
                SummarySection {
                    Section(title = stringResource(R.string.summary_streak_saved)) {
                        StreakSavedCard(save = streakSave)
                    }
                }
            }
        }

        if (state.records.isNotEmpty()) {
            item(key = SECTION_RECORDS) {
                SummarySection {
                    Section(
                        title = stringResource(
                            if (state.mode == SessionSummaryMode.HISTORICAL) {
                                R.string.summary_records_historical
                            } else {
                                R.string.summary_records
                            },
                        ),
                        accented = state.mode == SessionSummaryMode.JUST_FINISHED,
                    ) {
                        NewRecordsCard(records = state.records)
                    }
                }
            }
        }

        if (state.muscles.isNotEmpty()) {
            item(key = SECTION_MUSCLES) {
                SummarySection {
                    Section(title = stringResource(R.string.summary_muscles)) {
                        SessionMusclesCard(
                            contributions = state.muscles,
                            primary = state.primaryMuscles,
                            secondary = state.secondaryMuscles,
                        )
                    }
                }
            }
        }

        if (state.exercises.isNotEmpty()) {
            item(key = SECTION_EXERCISES) {
                SummarySection {
                    Section(
                        title = stringResource(R.string.summary_exercises),
                        trailing = { Eyebrow(text = formatCount(state.exercises.size)) },
                    ) {
                        ExerciseBreakdownCard(exercises = state.exercises)
                    }
                }
            }
        }

        item(key = SECTION_EFFORT) {
            SummarySection {
                Section(title = stringResource(R.string.summary_effort)) {
                    EffortCard(
                        rating = state.rating,
                        calories = state.calories,
                        caloriesLabel = state.caloriesLabel,
                        caloriesDraft = state.caloriesDraft,
                        heartRateAvg = state.heartRateAvg,
                        heartRateMax = state.heartRateMax,
                        isSaving = state.isSavingEffort,
                        onRate = { onEvent(SessionSummaryEvent.RatingChosen(it)) },
                        onEditCalories = { onEvent(SessionSummaryEvent.CaloriesEditRequested) },
                        onCaloriesDraftChange = { onEvent(SessionSummaryEvent.CaloriesChanged(it)) },
                        onSaveCalories = { onEvent(SessionSummaryEvent.CaloriesSaved) },
                        onCancelCalories = { onEvent(SessionSummaryEvent.CaloriesEditCancelled) },
                    )
                }
            }
        }

        item(key = SECTION_NOTES) {
            SummarySection {
                Section(title = stringResource(R.string.summary_notes)) {
                    NotesCard(
                        notes = state.notes,
                        draft = state.notesDraft,
                        isSaving = state.isSavingNotes,
                        emptyPrompt = stringResource(R.string.summary_notes_empty),
                        fieldLabel = stringResource(R.string.summary_notes_label),
                        onEdit = { onEvent(SessionSummaryEvent.NoteEditRequested) },
                        onDraftChange = { onEvent(SessionSummaryEvent.NoteChanged(it)) },
                        onSave = { onEvent(SessionSummaryEvent.NoteSaved) },
                        onCancel = { onEvent(SessionSummaryEvent.NoteEditCancelled) },
                    )
                }
            }
        }
    }
}

/** The screen margin and the gap to the next section, applied once per lazy item. */
@Composable
private fun SummarySection(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(
            horizontal = TitanTheme.spacing.screen,
            vertical = TitanTheme.spacing.md,
        ),
        content = content,
    )
}

/** What was done, when, and for how long. */
@Composable
private fun SummaryHeaderBlock(
    onRename: () -> Unit,
    mode: SessionSummaryMode,
    header: SummaryHeader,
    durationSeconds: Long,
) {
    val window = stringResource(
        R.string.summary_meta,
        stringResource(
            R.string.summary_time_range,
            formatTimeOfDay(header.startedAt),
            formatTimeOfDay(header.finishedAt),
        ),
        durationSeconds.seconds.formatAsClock(),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = TitanTheme.spacing.screen,
                end = TitanTheme.spacing.screen,
                bottom = TitanTheme.spacing.xxl,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Eyebrow(
            text = stringResource(
                if (mode == SessionSummaryMode.HISTORICAL) {
                    R.string.summary_logged
                } else {
                    R.string.summary_complete
                },
            ),
            color = if (mode == SessionSummaryMode.HISTORICAL) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        val rename = stringResource(R.string.summary_rename)
        Text(
            text = header.name ?: stringResource(R.string.summary_unnamed),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clickable(onClick = onRename)
                .semantics { onClick(label = rename, action = null) },
        )
        Text(
            text = formatSessionDate(header.startedAt),
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = window,
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** A [SectionHeading] and the block it introduces, at the gap the design gives that pair. */
@Composable
private fun Section(
    title: String,
    accented: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(
            text = title,
            color = if (accented) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            trailing = trailing,
        )
        content()
    }
}

/**
 * The two things the user can still do, pinned.
 *
 * @param showSaveAsTemplate whether there is anything to save.
 * @param canSaveAsTemplate whether it can be pressed right now, which is false only while a save is in flight.
 * @param showDone whether this mode owns the way out.
 */
@Composable
private fun SummaryActionBar(
    showSaveAsTemplate: Boolean,
    canSaveAsTemplate: Boolean,
    showDone: Boolean,
    onSaveAsTemplate: () -> Unit,
    onDone: () -> Unit,
) {
    if (!showSaveAsTemplate && !showDone) return

    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showSaveAsTemplate) {
                OutlinedButton(
                    onClick = onSaveAsTemplate,
                    enabled = canSaveAsTemplate,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(TEMPLATE_BUTTON_WEIGHT),
                ) {
                    Text(
                        text = stringResource(R.string.summary_save_template),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (showDone) {
                Button(
                    onClick = onDone,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.summary_done),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A session id that no longer resolves. */
@Composable
private fun MissingSession(contentPadding: PaddingValues) {
    EmptyState(
        glyph = "◷",
        title = stringResource(R.string.summary_missing_title),
        description = stringResource(R.string.summary_missing_body),
        modifier = Modifier.padding(contentPadding),
    )
}

/** The sentence a message is shown as. */
private fun SessionSummaryMessage.labelRes(): Int =
    when (this) {
        SessionSummaryMessage.NAME_SAVE_FAILED -> R.string.summary_error_rename
        SessionSummaryMessage.NOTES_SAVE_FAILED -> R.string.summary_error_notes
        SessionSummaryMessage.EFFORT_SAVE_FAILED -> R.string.summary_effort_save_failed
        SessionSummaryMessage.TEMPLATE_SAVED -> R.string.summary_template_saved
        SessionSummaryMessage.TEMPLATE_SAVE_FAILED -> R.string.summary_error_template
        SessionSummaryMessage.DELETE_FAILED -> R.string.summary_error_delete
    }

// Previews

@Preview(name = "Session summary", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenPreview() {
    PreviewScreen(previewState())
}

/** Every label at twice its size. */
@Preview(
    name = "Session summary - twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun SessionSummaryScreenLargeFontPreview() {
    PreviewScreen(previewState())
}

@Preview(name = "Session summary - dark", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenDarkPreview() {
    PreviewScreen(previewState(), theme = ThemePreference.DARK)
}

@Preview(name = "Session summary - nothing beaten", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenNoRecordsPreview() {
    PreviewScreen(previewState(records = emptyList(), notes = null))
}

@Preview(name = "Session summary - historical", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenHistoricalPreview() {
    PreviewScreen(previewState(mode = SessionSummaryMode.HISTORICAL))
}

@Preview(name = "Session summary - editing the note", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenNoteEditPreview() {
    PreviewScreen(previewState(notesDraft = "Felt strong on bench. Bumped to 80 kg × 5 for the top set."))
}

@Preview(name = "Session summary - saving a template", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenTemplatePreview() {
    PreviewScreen(previewState(templateName = "Push Day · Upper"))
}

@Preview(name = "Session summary - no such session", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenMissingPreview() {
    PreviewScreen(SessionSummaryUiState(mode = SessionSummaryMode.HISTORICAL, isLoading = false))
}

@Composable
internal fun PreviewScreen(
    state: SessionSummaryUiState,
    theme: ThemePreference = ThemePreference.LIGHT,
    reducedMotion: Boolean = false,
) {
    TitanTheme(theme = theme, reducedMotion = reducedMotion) {
        SessionSummaryScreen(state = state, onEvent = {}, onExit = {})
    }
}

/** A `@Preview` renders at the device's height and silently clips a screen with a pinned bar at the bottom. */
internal const val FULL_SCREEN_HEIGHT_DP = 900

/** How the pinned bar splits between its two actions. */
private const val TEMPLATE_BUTTON_WEIGHT = 1.4f

private const val SECTION_HEADER = "header"
private const val SECTION_STATS = "stats"
private const val SECTION_CELEBRATION = "celebration"
private const val SECTION_QUESTS = "quests"
private const val SECTION_ACHIEVEMENTS = "achievements"
private const val SECTION_STREAK = "streak"
private const val SECTION_RECORDS = "records"
private const val SECTION_MUSCLES = "muscles"
private const val SECTION_EXERCISES = "exercises"
private const val SECTION_EFFORT = "effort"
private const val SECTION_NOTES = "notes"
