package com.titan.feature.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.DiscardSessionDialog
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.component.LevelHeader
import com.titan.feature.home.component.QuestSection
import com.titan.feature.home.component.QuickStartSection
import com.titan.feature.home.component.RecentRecordSection
import com.titan.feature.home.component.ResumeCard
import com.titan.feature.home.component.VolumeSection
import com.titan.feature.home.component.WeekSection
import kotlinx.coroutines.flow.filterNotNull

/**
 * The dashboard, wired to its ViewModel.
 *
 * @param onResumeSession the open workout should be picked back up; the id is the session to open.
 * @param onStartEmptySession the user wants a workout they will build as they go.
 * @param onStartFromTemplates the user wants to pick a template first.
 * @param onStartFromTemplate the user picked one from the quick-start list.
 * @param onOpenSessions the week card was tapped: the user wants the sessions it is counting.
 * @param onOpenRecords the recent-PR card was tapped: the user wants every record, not the one.
 * @param onOpenStats the volume chart was tapped: the user wants the figures behind the shape.
 */
@Composable
fun HomeRoute(
    onResumeSession: (sessionId: Long) -> Unit,
    onStartEmptySession: () -> Unit,
    onStartFromTemplates: () -> Unit,
    onStartFromTemplate: (templateId: Long) -> Unit,
    onOpenSessions: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenQuestLog: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HomeScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onResumeSession = onResumeSession,
        onStartEmptySession = onStartEmptySession,
        onStartFromTemplates = onStartFromTemplates,
        onStartFromTemplate = onStartFromTemplate,
        onOpenSessions = onOpenSessions,
        onOpenRecords = onOpenRecords,
        onOpenStats = onOpenStats,
        onOpenQuestLog = onOpenQuestLog,
        modifier = modifier,
    )
}

/** Where the app lands, and the shortest route from opening it to logging a set. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    onResumeSession: (sessionId: Long) -> Unit,
    onStartEmptySession: () -> Unit,
    onStartFromTemplates: () -> Unit,
    onStartFromTemplate: (templateId: Long) -> Unit,
    onOpenSessions: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenQuestLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message?.let { stringResource(it.textRes()) }

    val currentMessage by rememberUpdatedState(message)
    LaunchedEffect(Unit) {
        snapshotFlow { currentMessage }
            .filterNotNull()
            .collect { text ->
                onEvent(HomeEvent.MessageShown)
                snackbarHostState.showSnackbar(text)
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            if (!state.isLoading) {
                state.level?.let { level ->
                    LevelHeader(level = level)
                }
                state.resume?.let { resume ->
                    ResumeCard(
                        resume = resume,
                        onResume = { onResumeSession(resume.sessionId) },
                        onDiscard = { onEvent(HomeEvent.DiscardRequested) },
                    )
                }
                state.week?.let { week ->
                    WeekSection(week = week, onClick = onOpenSessions)
                }
                state.quests?.let { quests ->
                    QuestSection(quests = quests, onClick = onOpenQuestLog)
                }

                QuickStartSection(
                    templates = state.templates,
                    onStartEmptySession = onStartEmptySession,
                    onStartFromTemplates = onStartFromTemplates,
                    onStartFromTemplate = onStartFromTemplate,
                    enabled = state.resume == null,
                    isFirstLaunch = state.week == null,
                )

                state.recentRecord?.let { record ->
                    RecentRecordSection(record = record, onClick = onOpenRecords)
                }
                if (state.volume.isNotEmpty()) {
                    VolumeSection(weeks = state.volume, onClick = onOpenStats)
                }
            }
        }
    }

    if (state.confirmingDiscard) {
        val loggedSets = remember { state.resume?.loggedSets ?: 0 }

        DiscardSessionDialog(
            loggedSets = loggedSets,
            onConfirm = { onEvent(HomeEvent.DiscardConfirmed) },
            onDismiss = { onEvent(HomeEvent.DiscardDismissed) },
            isDiscarding = state.isDiscarding,
        )
    }
}

/** What a message says. */
@StringRes
internal fun HomeMessage.textRes(): Int =
    when (this) {
        HomeMessage.DISCARD_FAILED -> R.string.home_discard_failed
    }

// Previews

@Preview(name = "Home", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = previewHome())
    }
}

@Preview(name = "Home, dark", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        HomePreview(state = previewHome())
    }
}

@Preview(name = "Home - nothing running", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenIdlePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = previewHome(resume = null))
    }
}

@Preview(name = "Home - a paused workout", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenPausedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = previewHome(resume = PREVIEW_PAUSED))
    }
}

/** A user a fortnight in: a level, a week and a streak, and no progression cards at all. */
@Preview(name = "Home - a fortnight in", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenPartialPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = previewPartialHome())
    }
}

@Preview(name = "Home - first launch", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenFirstLaunchPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = HomeUiState(isLoading = false))
    }
}

@Preview(name = "Home - discarding", showBackground = true, heightDp = 720)
@Composable
fun HomeScreenDiscardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = previewHome().copy(confirmingDiscard = true))
    }
}

/** Every label at twice its size. */
@Preview(name = "Home - twice the font", showBackground = true, heightDp = 1000, fontScale = 2f)
@Composable
fun HomeScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        HomePreview(state = previewHome())
    }
}

/** The screen with its navigations tied off. */
@Composable
private fun HomePreview(state: HomeUiState) {
    HomeScreen(
        state = state,
        onEvent = {},
        onResumeSession = {},
        onStartEmptySession = {},
        onStartFromTemplates = {},
        onStartFromTemplate = {},
        onOpenSessions = {},
        onOpenRecords = {},
        onOpenStats = {},
        onOpenQuestLog = {},
    )
}
