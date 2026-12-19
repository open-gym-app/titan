package com.titan.feature.progression.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.test.TitanTestTags
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.stats.component.ExploreSection
import com.titan.feature.progression.stats.component.MuscleMapCard
import com.titan.feature.progression.stats.component.StatsExploreActions
import com.titan.feature.progression.stats.component.StatsSummaryGrid
import com.titan.feature.progression.stats.component.TimeframeSelector
import com.titan.feature.progression.stats.component.VolumeHeroCard

/** The Stats tab, wired. */
@Composable
fun StatsRoute(
    actions: StatsExploreActions,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    StatsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        actions = actions,
        modifier = modifier,
    )
}

/** What the training added up to, over a window the user chooses. */
@Composable
fun StatsScreen(
    state: StatsUiState,
    onEvent: (StatsEvent) -> Unit,
    actions: StatsExploreActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(TitanTheme.spacing.screen)
            .testTag(TitanTestTags.STATS_OVERVIEW),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        TimeframeSelector(
            selected = state.timeframe,
            onSelect = { onEvent(StatsEvent.TimeframeSelected(it)) },
        )

        if (!state.isLoading) {
            when (state.emptiness) {
                StatsEmptiness.FIRST_RUN -> FirstRunState()

                StatsEmptiness.QUIET_PERIOD -> QuietPeriodState(
                    onWidenTimeframe = { onEvent(StatsEvent.TimeframeSelected(StatsTimeframe.ALL)) },
                )

                null -> Readings(state = state)
            }

            ExploreSection(actions = actions)
        }
    }
}

/** The hero, the grid and the map. */
@Composable
private fun Readings(
    state: StatsUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        state.volume?.let { volume ->
            VolumeHeroCard(
                state = volume,
                modifier = Modifier.testTag(TitanTestTags.STATS_VOLUME_HERO),
            )
        }
        state.summary?.let { summary -> StatsSummaryGrid(state = summary) }

        if (state.muscles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                SectionHeading(text = stringResource(R.string.stats_muscles_heading))
                MuscleMapCard(muscles = state.muscles)
            }
        }
    }
}

/** Nothing, ever. */
@Composable
private fun FirstRunState(modifier: Modifier = Modifier) {
    EmptyState(
        title = stringResource(R.string.stats_empty_first_run_title),
        description = stringResource(R.string.stats_empty_first_run_body),
        glyph = stringResource(R.string.stats_empty_glyph),
        modifier = modifier,
    )
}

/** Nothing in this window. */
@Composable
private fun QuietPeriodState(
    onWidenTimeframe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        title = stringResource(R.string.stats_empty_quiet_title),
        description = stringResource(R.string.stats_empty_quiet_body),
        glyph = stringResource(R.string.stats_empty_glyph),
        actionLabel = stringResource(R.string.stats_empty_quiet_action),
        action = onWidenTimeframe,
        modifier = modifier,
    )
}

// Previews

private val previewActions = StatsExploreActions(
    onOpenRecords = {},
    onOpenExerciseProgression = {},
    onOpenQuestLog = {},
    onOpenMeasurements = {},
    onOpenCalendar = {},
)

private fun previewState(
    timeframe: StatsTimeframe = StatsTimeframe.DEFAULT,
    emptiness: StatsEmptiness? = null,
): StatsUiState =
    StatsUiState(
        timeframe = timeframe,
        isLoading = false,
        emptiness = emptiness,
        volume = if (emptiness == null) previewVolume() else null,
        summary = if (emptiness == null) previewSummary() else null,
        muscles = if (emptiness == null) previewMuscles() else emptyList(),
    )

@Preview(name = "Stats", showBackground = true, widthDp = 360, heightDp = 1200)
@Composable
fun StatsScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StatsScreen(state = previewState(), onEvent = {}, actions = previewActions)
    }
}

/** Every label at twice its size. */
@Preview(name = "Stats - twice the font", showBackground = true, widthDp = 360, heightDp = 2000, fontScale = 2f)
@Composable
fun StatsScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StatsScreen(state = previewState(), onEvent = {}, actions = previewActions)
    }
}

@Preview(name = "Stats - dark", showBackground = true, widthDp = 360, heightDp = 1200)
@Composable
fun StatsScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        StatsScreen(state = previewState(), onEvent = {}, actions = previewActions)
    }
}

@Preview(name = "Stats - a week", showBackground = true, widthDp = 360, heightDp = 1200)
@Composable
fun StatsScreenWeekPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StatsScreen(
            state = previewState(timeframe = StatsTimeframe.WEEK),
            onEvent = {},
            actions = previewActions,
        )
    }
}

@Preview(name = "Stats - nothing logged yet", showBackground = true, widthDp = 360, heightDp = 700)
@Composable
fun StatsScreenFirstRunPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StatsScreen(
            state = previewState(emptiness = StatsEmptiness.FIRST_RUN),
            onEvent = {},
            actions = previewActions,
        )
    }
}

@Preview(name = "Stats - a quiet window", showBackground = true, widthDp = 360, heightDp = 700)
@Composable
fun StatsScreenQuietPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StatsScreen(
            state = previewState(timeframe = StatsTimeframe.MONTH, emptiness = StatsEmptiness.QUIET_PERIOD),
            onEvent = {},
            actions = previewActions,
        )
    }
}

@Preview(name = "Stats - loading", showBackground = true, widthDp = 360, heightDp = 400)
@Composable
fun StatsScreenLoadingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StatsScreen(state = StatsUiState(), onEvent = {}, actions = previewActions)
    }
}
