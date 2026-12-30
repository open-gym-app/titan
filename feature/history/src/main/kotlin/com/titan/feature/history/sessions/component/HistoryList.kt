package com.titan.feature.history.sessions.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.SessionRow
import com.titan.core.ui.format.formatMonthAndYear
import com.titan.core.ui.test.TitanTestTags
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.sessions.SessionMonth
import com.titan.feature.history.sessions.SessionsUiState
import kotlinx.coroutines.flow.first

/** Everything the user has logged, newest first, under a heading per month. */
@Composable
internal fun HistoryList(
    state: SessionsUiState,
    listState: LazyListState,
    onSessionClick: (sessionId: Long) -> Unit,
    onSessionLongClick: (sessionId: Long) -> Unit,
    onMoreNeeded: (shown: Int) -> Unit,
    onStartSession: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deleteLabel = stringResource(com.titan.core.ui.R.string.delete_session_action)

    val currentOnMoreNeeded by rememberUpdatedState(onMoreNeeded)
    val shown = state.months.sumOf { it.sessions.size }

    LaunchedEffect(listState, shown, state.hasMore) {
        if (!state.hasMore) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.first { it >= shown / 2 }
        currentOnMoreNeeded(shown)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag(TitanTestTags.SESSIONS_HISTORY_LIST),
        cacheWindow = CACHE_WINDOW,
    ) {
        if (state.months.isEmpty()) {
            if (!state.isLoading) {
                item(key = EMPTY_KEY) {
                    HistoryEmptyState(
                        hasFilters = state.hasFilters,
                        onStartSession = onStartSession,
                        onClearFilters = onClearFilters,
                    )
                }
            }
            return@LazyColumn
        }

        state.months.forEach { month ->
            item(key = "month-${month.month}") {
                MonthHeading(month = month)
            }
            items(items = month.sessions, key = { it.id }) { session ->
                SessionRow(
                    name = session.name,
                    startedAt = session.startedAt,
                    duration = session.duration,
                    totalSets = session.totalSets,
                    totalVolume = session.totalVolume,
                    timedSeconds = session.timedSeconds,
                    totalDistance = session.totalDistance,
                    hasRecord = session.hasRecord,
                    isToday = session.isToday,
                    onClick = { onSessionClick(session.id) },
                    onLongClick = { onSessionLongClick(session.id) },
                    onLongClickLabel = deleteLabel,
                )
                HairlineDivider()
            }
        }

        item(key = FOOTER_KEY) {
            Spacer(modifier = Modifier.height(TitanTheme.spacing.section))
        }
    }
}

/** `APRIL 2026 · 4`, with the shared [SectionHeading]'s rule running out to the margin. */
@Composable
private fun MonthHeading(
    month: SessionMonth,
    modifier: Modifier = Modifier,
) {
    val heading = stringResource(
        R.string.sessions_month_heading,
        formatMonthAndYear(month.month),
        month.sessions.size,
    )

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

/** The two empty states, which are not the same state. */
@Composable
private fun HistoryEmptyState(
    hasFilters: Boolean,
    onStartSession: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hasFilters) {
        EmptyState(
            glyph = stringResource(R.string.sessions_glyph_search),
            title = stringResource(R.string.sessions_no_results_title),
            description = stringResource(R.string.sessions_no_results_description),
            actionLabel = stringResource(R.string.sessions_clear_filters),
            action = onClearFilters,
            modifier = modifier,
        )
    } else {
        EmptyState(
            glyph = stringResource(R.string.sessions_glyph_empty),
            title = stringResource(R.string.sessions_empty_title),
            description = stringResource(R.string.sessions_empty_description),
            actionLabel = stringResource(R.string.sessions_empty_action),
            action = onStartSession,
            modifier = modifier,
        )
    }
}

private const val EMPTY_KEY = "empty"
private const val FOOTER_KEY = "footer"

/** Rows kept composed around the viewport: one viewport ahead of a fling, half of one behind it. */
private val CACHE_WINDOW = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.5f)
