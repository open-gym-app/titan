package com.titan.feature.progression.exercise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.label
import com.titan.core.ui.component.labelOrNull
import com.titan.core.ui.test.TitanTestTags
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.exercise.component.ExerciseChooser
import com.titan.feature.progression.exercise.component.ExerciseRecordCards
import com.titan.feature.progression.exercise.component.ExerciseTrendCards
import com.titan.feature.progression.exercise.component.RecentAttemptsTable
import com.titan.feature.progression.stats.StatsTimeframe
import com.titan.feature.progression.stats.component.TimeframeSelector
import com.titan.core.ui.R as CoreR

/** The per-exercise drill-down, wired. */
@Composable
fun ExerciseProgressionRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExerciseProgressionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ExerciseProgressionScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        modifier = modifier,
    )
}

/** One lift: its bests, where it is going, and what it has done session by session. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseProgressionScreen(
    state: ExerciseProgressionUiState,
    onEvent: (ExerciseProgressionEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        topBar = {
            TopAppBar(
                title = { ExerciseTitle(exercise = state.exercise) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.progression_detail_back),
                        )
                    }
                },
                actions = {
                    if (state.exercise != null) {
                        IconButton(onClick = { onEvent(ExerciseProgressionEvent.ExerciseCleared) }) {
                            Icon(
                                imageVector = Icons.Outlined.SwapHoriz,
                                contentDescription = stringResource(R.string.exercise_switch),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        val body = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        if (state.exercise == null && !state.isLoading) {
            ChooserBody(state = state, onEvent = onEvent, modifier = body)
        } else {
            DrillDown(state = state, onEvent = onEvent, modifier = body)
        }
    }
}

/** The bar's title: the lift's name over what it is, or the screen's own name on the chooser. */
@Composable
private fun ExerciseTitle(exercise: Exercise?) {
    if (exercise == null) {
        Text(text = stringResource(R.string.exercise_progression_title), maxLines = 1)
        return
    }

    val qualifiers = listOfNotNull(exercise.equipmentType?.labelOrNull(), exercise.type.label())

    Column {
        Text(text = exercise.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Eyebrow(text = qualifiers.joinToString(stringResource(CoreR.string.exercise_meta_separator)))
    }
}

/** The chooser, or the line for a user who has nothing to choose from. */
@Composable
private fun ChooserBody(
    state: ExerciseProgressionUiState,
    onEvent: (ExerciseProgressionEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.choices.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.exercise_empty_nothing_title),
            description = stringResource(R.string.exercise_empty_nothing_body),
            glyph = stringResource(R.string.exercise_empty_glyph),
            modifier = modifier.padding(TitanTheme.spacing.screen),
        )
        return
    }

    ExerciseChooser(
        choices = state.choices,
        onSelect = { onEvent(ExerciseProgressionEvent.ExerciseSelected(it)) },
        modifier = modifier.testTag(TitanTestTags.EXERCISE_CHOOSER),
        contentPadding = PaddingValues(TitanTheme.spacing.screen),
    )
}

/** The lift: its window, and whatever the window has to say. */
@Composable
private fun DrillDown(
    state: ExerciseProgressionUiState,
    onEvent: (ExerciseProgressionEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        if (state.isExerciseSelected) {
            TimeframeSelector(
                selected = state.timeframe,
                onSelect = { onEvent(ExerciseProgressionEvent.TimeframeSelected(it)) },
            )
        }

        val progression = state.progression
        if (!state.isLoading && progression != null) {
            Readings(state = state, progression = progression, onEvent = onEvent)
        }
    }
}

/** The cards, whatever comes after them, and the table. */
@Composable
private fun Readings(
    state: ExerciseProgressionUiState,
    progression: ExerciseProgression,
    onEvent: (ExerciseProgressionEvent) -> Unit,
) {
    if (state.emptiness == ExerciseEmptiness.NEVER_TRAINED) {
        EmptyState(
            title = stringResource(R.string.exercise_empty_never_title),
            description = stringResource(R.string.exercise_empty_never_body),
            glyph = stringResource(R.string.exercise_empty_glyph),
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section)) {
        ExerciseRecordCards(
            progression = progression,
            exerciseType = state.exercise?.type ?: ExerciseType.STRENGTH,
        )

        when (state.emptiness) {
            ExerciseEmptiness.QUIET_PERIOD -> EmptyState(
                title = stringResource(R.string.exercise_empty_quiet_title),
                description = stringResource(R.string.exercise_empty_quiet_body),
                glyph = stringResource(R.string.exercise_empty_glyph),
                actionLabel = stringResource(R.string.exercise_empty_quiet_action),
                action = { onEvent(ExerciseProgressionEvent.TimeframeSelected(StatsTimeframe.ALL)) },
            )

            ExerciseEmptiness.SINGLE_SESSION -> EmptyState(
                title = stringResource(R.string.exercise_empty_single_title),
                description = stringResource(R.string.exercise_empty_single_body),
                glyph = stringResource(R.string.exercise_empty_glyph),
            )

            else -> ExerciseTrendCards(
                progression = progression,
                modifier = Modifier.testTag(TitanTestTags.EXERCISE_PROGRESSION_CHART),
            )
        }

        if (state.recentAttempts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                SectionHeading(text = stringResource(R.string.exercise_attempts_heading))
                RecentAttemptsTable(
                    attempts = state.recentAttempts,
                    recordSessionId = progression.attempts
                        .lastOrNull()
                        ?.sessionId
                        ?.takeIf { progression.newRecords.isNotEmpty() },
                )
            }
        }
    }
}

// Previews

@Preview(name = "Exercise progression", showBackground = true, widthDp = 360, heightDp = 1100)
@Composable
fun ExerciseProgressionScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseProgressionScreen(state = previewState(), onEvent = {}, onBack = {})
    }
}

/** Every label at twice its size. */
@Preview(
    name = "Exercise progression - twice the font",
    showBackground = true,
    widthDp = 360,
    heightDp = 1800,
    fontScale = 2f,
)
@Composable
fun ExerciseProgressionScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseProgressionScreen(state = previewState(), onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise progression - dark", showBackground = true, widthDp = 360, heightDp = 1100)
@Composable
fun ExerciseProgressionScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ExerciseProgressionScreen(state = previewState(), onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise progression - the chooser", showBackground = true, widthDp = 360, heightDp = 500)
@Composable
fun ExerciseProgressionChooserPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseProgressionScreen(state = previewChooserState(), onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise progression - one session", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun ExerciseProgressionSingleSessionPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseProgressionScreen(state = previewSingleSessionState(), onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise progression - a quiet window", showBackground = true, widthDp = 360, heightDp = 700)
@Composable
fun ExerciseProgressionQuietPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseProgressionScreen(state = previewQuietState(), onEvent = {}, onBack = {})
    }
}

@Preview(name = "Exercise progression - nothing logged", showBackground = true, widthDp = 360, heightDp = 500)
@Composable
fun ExerciseProgressionNothingLoggedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ExerciseProgressionScreen(
            state = ExerciseProgressionUiState(isLoading = false),
            onEvent = {},
            onBack = {},
        )
    }
}
