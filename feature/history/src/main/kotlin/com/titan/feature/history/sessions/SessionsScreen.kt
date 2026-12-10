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
 * @param onSessionClick a row was tapped. The recap it opens lives in `:feature:session`, so
 *   this is hoisted all the way to `:app` — see `historyGraph`.
 * @param onStartSession the `+ NEW` action and the empty state's way out. Opens the
 *   new-session flow, which is also another module's.
 * @param onTemplateClick a template row was tapped. The editor is this module's own, but the
 *   push is still `:app`'s — the `NavController` belongs to it.
 * @param onNewTemplate the templates tab's `+ NEW`, and the way out of an empty one. Opens the
 *   same editor on nothing.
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

/**
 * Everything the user has done, in the three ways they might go looking for it.
 *
 * ### Three tabs, one destination
 *
 * History, templates and calendar are one screen rather than three, because they are three
 * readings of the same data and the user moves between them constantly — a day tapped on the
 * calendar *is* a filter on the history. As separate destinations that tap would be a
 * navigation with an argument, and the back stack would fill with a screen the user was only
 * passing through.
 *
 * ### What each tab keeps when you leave it
 *
 * Its scroll position, and — since the filters live in the ViewModel — its filters. The three
 * scroll states are remembered *here* rather than inside the panes: only one pane is composed
 * at a time, so a state remembered inside one would be discarded the moment the user switched
 * away from it, which is precisely the thing that has to survive.
 *
 * ### The chrome belongs to the history
 *
 * The search box and the date sheet narrow the history and nothing else, so they are drawn
 * only on that tab — see [SessionsHeader]. The calendar deliberately ignores them: it is a way
 * of reading a month, not a view of the current search.
 */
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

    // Which controls are open is the screen's own business — nothing outside it acts on the
    // answer, and the ViewModel would be carrying two booleans it could never do anything
    // with. `rememberSaveable` is what makes them survive a rotation anyway.
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var datesOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }

    // Deliberately *not* saveable, which is the whole of its job: it means "the user just
    // asked for the box", which is only ever true in the composition that handled the tap.
    // See `ExerciseLibraryScreen`, where the same pair is documented at length.
    var searchFocusRequested by remember { mutableStateOf(false) }

    // A viewport of rows composed ahead in idle time, not the default one item. Traced on a
    // 120 Hz mid-range phone (#42), more than half the rows a fling brought in were composed
    // *inside* the frame that first placed them, because one-ahead cannot keep up with a
    // list moving two rows a frame — and those synchronous compositions were the frames that
    // missed. Half a viewport behind keeps a reversal from paying it all again.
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

    // Collapsing clears the query rather than hiding a box that still holds one, matching the
    // library: the alternative strands the user with a list narrowed to four rows, nothing on
    // screen saying by what, and the control that would say so now closed.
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
        // The tab is inside the shell's own `Scaffold`, which has already inset the content
        // for the system bars and padded the `NavHost` by it. Asking again would push the
        // header down twice.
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
                // Below the tab strip's rule rather than above it: the box belongs to the
                // list it is narrowing, and pushing those rows down is what says so.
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
            // Titled as its row is: the name, or the time it started for one never named.
            title = deletion.name ?: formatTimeOfDay(deletion.startedAt),
            isImported = deletion.isImported,
            isDeleting = deletion.isDeleting,
            onConfirm = { onEvent(SessionsEvent.SessionDeleteConfirmed) },
            onDismiss = { onEvent(SessionsEvent.SessionDeleteDismissed) },
        )
    }
}

/**
 * Whichever of the two dialogs a template row's overflow menu opened.
 *
 * Rename and duplicate are one `TemplateNameDialog` with different words on it, because they
 * ask the same question and refuse the same way — see [TemplateAction]. Delete is its own,
 * because it asks whether rather than what.
 */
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
            // Only the copy says anything: a rename is self-evident, and a line of prose over a
            // field the user opened to fix a typo is one more thing to read past.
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

/** See the cache window on the history list's state, in [SessionsScreen]. */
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

// ─── Previews ───────────────────────────────────────────────────────────────────────────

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

/**
 * Every label at twice its size — the bar #40 holds every screen to, on the pattern Home set.
 *
 * Recorded rather than argued about: the reference image is the evidence, it is a screenshot
 * test like any other, and a change that starts clipping or overlapping something at 2x fails
 * the build. Robolectric's font metrics are not a phone's, so the device walk in
 * docs/ACCESSIBILITY.md is still the result; this is what keeps it from rotting.
 */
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
