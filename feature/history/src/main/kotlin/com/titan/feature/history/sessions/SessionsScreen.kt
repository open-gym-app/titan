package com.titan.feature.history.sessions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.DeleteSessionDialog
import com.titan.core.ui.component.TemplateNameDialog
import com.titan.core.ui.component.TitanSearchField
import com.titan.core.ui.component.TitanTabRow
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.sessions.component.CalendarPane
import com.titan.feature.history.sessions.component.DateFilterSheet
import com.titan.feature.history.sessions.component.DeleteTemplateDialog
import com.titan.feature.history.sessions.component.HistoryList
import com.titan.feature.history.sessions.component.SessionsHeader
import com.titan.feature.history.sessions.component.TemplateList
import com.titan.feature.history.sessions.component.sessionsTabLabels

/**
 * The Sessions tab, wired to its ViewModel.
 *
 * @param onSessionClick a row was tapped.
 * @param onStartSession the `+ NEW` action and the empty state's way out.
 * @param onTemplateClick a template row was tapped.
 * @param onNewTemplate the templates tab's `+ NEW`, and the way out of an empty one.
 */
@Composable
fun SessionsRoute(
    onSessionClick: (sessionId: Long) -> Unit,
    onStartSession: () -> Unit,
    onTemplateClick: (templateId: Long) -> Unit,
    onNewTemplate: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SessionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SessionsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onSessionClick = onSessionClick,
        onStartSession = onStartSession,
        onTemplateClick = onTemplateClick,
        onNewTemplate = onNewTemplate,
        modifier = modifier,
    )
}

/** Everything the user has done, in the three ways they might go looking for it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionsScreen(
    state: SessionsUiState,
    onEvent: (SessionsEvent) -> Unit,
    onSessionClick: (sessionId: Long) -> Unit,
    onStartSession: () -> Unit,
    modifier: Modifier = Modifier,
    onTemplateClick: (templateId: Long) -> Unit = {},
    onNewTemplate: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message
    val messageText = message?.let { stringResource(it.labelRes()) }

    LaunchedEffect(message, messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            onEvent(SessionsEvent.MessageShown)
        }
    }

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var datesOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }

    var searchFocusRequested by remember { mutableStateOf(false) }

    val historyListState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(
            aheadFraction = HISTORY_CACHE_AHEAD,
            behindFraction = HISTORY_CACHE_BEHIND,
        ),
    )
    val templateListState = rememberLazyListState()
    val calendarScrollState = rememberScrollState()

    LaunchedEffect(searchFocusRequested) {
        if (searchFocusRequested) {
            searchFocus.requestFocus()
            searchFocusRequested = false
        }
    }

    val onToggleSearch = {
        if (searchExpanded && state.query.isNotEmpty()) {
            onEvent(SessionsEvent.QueryChanged(""))
        }
        searchExpanded = !searchExpanded
        searchFocusRequested = searchExpanded
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                SessionsHeader(
                    state = state,
                    searchExpanded = searchExpanded,
                    onToggleSearch = onToggleSearch,
                    onOpenDates = { datesOpen = true },
                    onNewSession = onStartSession,
                    onNewTemplate = onNewTemplate,
                )
                TitanTabRow(
                    labels = sessionsTabLabels(),
                    selectedIndex = state.tab.ordinal,
                    onSelect = { index ->
                        onEvent(SessionsEvent.TabSelected(SessionsTab.entries[index]))
                    },
                )
                AnimatedVisibility(visible = searchExpanded && state.tab == SessionsTab.HISTORY) {
                    TitanSearchField(
                        query = state.query,
                        onQueryChange = { onEvent(SessionsEvent.QueryChanged(it)) },
                        placeholder = stringResource(R.string.sessions_search_placeholder),
                        focusRequester = searchFocus,
                        modifier = Modifier.padding(
                            horizontal = TitanTheme.spacing.screen,
                            vertical = TitanTheme.spacing.md,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        val content = Modifier.padding(innerPadding)

        when (state.tab) {
            SessionsTab.HISTORY -> HistoryList(
                state = state,
                listState = historyListState,
                onSessionClick = onSessionClick,
                onSessionLongClick = { onEvent(SessionsEvent.SessionDeleteRequested(it)) },
                onStartSession = onStartSession,
                onClearFilters = { onEvent(SessionsEvent.SearchAndFiltersCleared) },
                modifier = content,
            )

            SessionsTab.TEMPLATES -> TemplateList(
                state = state,
                listState = templateListState,
                onEvent = onEvent,
                onTemplateClick = onTemplateClick,
                onNewTemplate = onNewTemplate,
                modifier = content,
            )

            SessionsTab.CALENDAR -> CalendarPane(
                page = state.calendar,
                scrollState = calendarScrollState,
                onDayClick = { onEvent(SessionsEvent.CalendarDaySelected(it)) },
                onMonthChange = { onEvent(SessionsEvent.CalendarMonthChanged(it)) },
                modifier = content,
            )
        }
    }

    if (datesOpen) {
        DateFilterSheet(
            filter = state.dateFilter,
            onFilterSelected = { onEvent(SessionsEvent.DateFilterSelected(it)) },
            onDismiss = { datesOpen = false },
        )
    }

    TemplateActionDialogs(action = state.templateAction, onEvent = onEvent)

    state.sessionDeletion?.let { deletion ->
        DeleteSessionDialog(
            title = deletion.name ?: formatTimeOfDay(deletion.startedAt),
            isImported = deletion.isImported,
            isDeleting = deletion.isDeleting,
            onConfirm = { onEvent(SessionsEvent.SessionDeleteConfirmed) },
            onDismiss = { onEvent(SessionsEvent.SessionDeleteDismissed) },
        )
    }
}

/** Whichever of the two dialogs a template row's overflow menu opened. */
@Composable
private fun TemplateActionDialogs(
    action: TemplateAction?,
    onEvent: (SessionsEvent) -> Unit,
) {
    when (action) {
        null -> Unit

        is TemplateAction.Naming -> TemplateNameDialog(
            name = action.name,
            onNameChange = { onEvent(SessionsEvent.TemplateNameChanged(it)) },
            onConfirm = { onEvent(SessionsEvent.TemplateNameConfirmed) },
            onDismiss = { onEvent(SessionsEvent.TemplateActionDismissed) },
            title = stringResource(
                when (action.kind) {
                    TemplateNaming.RENAME -> R.string.sessions_template_rename_title
                    TemplateNaming.DUPLICATE -> R.string.sessions_template_duplicate_title
                },
            ),
            confirmLabel = stringResource(
                when (action.kind) {
                    TemplateNaming.RENAME -> R.string.sessions_template_rename_confirm
                    TemplateNaming.DUPLICATE -> R.string.sessions_template_duplicate_confirm
                },
            ),
            category = action.category,
            onCategoryChange = { onEvent(SessionsEvent.TemplateCategoryChanged(it)) },
            body = stringResource(R.string.sessions_template_duplicate_body)
                .takeIf { action.kind == TemplateNaming.DUPLICATE },
            error = stringResource(R.string.sessions_template_name_taken)
                .takeIf { action.nameTaken },
            isSaving = action.isSaving,
        )

        is TemplateAction.Deleting -> DeleteTemplateDialog(
            name = action.name,
            isDeleting = action.isDeleting,
            onConfirm = { onEvent(SessionsEvent.TemplateDeleteConfirmed) },
            onDismiss = { onEvent(SessionsEvent.TemplateActionDismissed) },
        )
    }
}

/** How far ahead of the viewport the list composes, in viewports. */
private const val HISTORY_CACHE_AHEAD = 1f
private const val HISTORY_CACHE_BEHIND = 0.5f

/** The sentence a message is shown as. */
private fun SessionsMessage.labelRes(): Int =
    when (this) {
        SessionsMessage.TEMPLATE_DUPLICATED -> R.string.sessions_template_duplicated
        SessionsMessage.TEMPLATE_DELETED -> R.string.sessions_template_deleted
        SessionsMessage.TEMPLATE_GONE -> R.string.sessions_template_gone
        SessionsMessage.TEMPLATE_ACTION_FAILED -> R.string.sessions_template_failed
        SessionsMessage.SESSION_DELETED -> R.string.sessions_session_deleted
        SessionsMessage.SESSION_GONE -> R.string.sessions_session_gone
        SessionsMessage.SESSION_DELETE_FAILED -> R.string.sessions_session_delete_failed
    }

// Previews

@Preview(name = "Sessions - history", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = previewState(),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

/** Every label at twice its size. */
@Preview(name = "Sessions - twice the font", showBackground = true, heightDp = 1200, fontScale = 2f)
@Composable
fun SessionsScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = previewState(),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

@Preview(name = "Sessions - history, dark", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        SessionsScreen(
            state = previewState(),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

@Preview(name = "Sessions - templates", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenTemplatesPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = previewState(tab = SessionsTab.TEMPLATES),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

@Preview(name = "Sessions - calendar", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenCalendarPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = previewState(tab = SessionsTab.CALENDAR),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

@Preview(name = "Sessions - nothing logged", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = SessionsUiState(isLoading = false, isLoadingTemplates = false),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

@Preview(name = "Sessions - nothing matches", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenNoResultsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = previewState().copy(query = "deadlift", months = emptyList(), matchCount = 0),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}

@Preview(name = "Sessions - no templates", showBackground = true, heightDp = 720)
@Composable
fun SessionsScreenNoTemplatesPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionsScreen(
            state = previewState(tab = SessionsTab.TEMPLATES).copy(templates = emptyList()),
            onEvent = {},
            onSessionClick = {},
            onStartSession = {},
        )
    }
}
