package com.titan.feature.history.sessions.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.format.formatMonthAndYear
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.sessions.DateFilter
import com.titan.feature.history.sessions.SessionsTab
import com.titan.feature.history.sessions.SessionsUiState

/** The tab's own header: what is in here, and the three things to do about it. */
@Composable
internal fun SessionsHeader(
    state: SessionsUiState,
    searchExpanded: Boolean,
    onToggleSearch: () -> Unit,
    onOpenDates: () -> Unit,
    onNewSession: () -> Unit,
    onNewTemplate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val makingTemplate = state.tab == SessionsTab.TEMPLATES
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = TitanTheme.spacing.screen, end = TitanTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Eyebrow(text = state.subtitle(), modifier = Modifier.weight(1f))

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.tab == SessionsTab.HISTORY) {
                IconButton(onClick = onToggleSearch) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.sessions_search),
                        tint = if (searchExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                DateFilterButton(filter = state.dateFilter, onClick = onOpenDates)
            }
            val newDescription = stringResource(
                if (makingTemplate) R.string.sessions_new_template_description else R.string.sessions_new_description,
            )
            TextButton(
                onClick = if (makingTemplate) onNewTemplate else onNewSession,
                modifier = Modifier.semantics { contentDescription = newDescription },
            ) {
                Eyebrow(
                    text = stringResource(R.string.sessions_new),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** The way into the date sheet, tinted and filled when a window is set. */
@Composable
private fun DateFilterButton(
    filter: DateFilter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtering = filter != DateFilter.All

    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = if (filtering) Icons.Filled.DateRange else Icons.Outlined.DateRange,
            contentDescription = stringResource(R.string.sessions_dates),
            tint = if (filtering) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * `24 SESSIONS`, `6 OF 24`, `6 TEMPLATES`, `APRIL 2026 · 13 SESSIONS` — and nothing at all until the read that answers
 * it has landed.
 */
@Composable
private fun SessionsUiState.subtitle(): String =
    when (tab) {
        SessionsTab.HISTORY -> when {
            isLoading -> ""
            hasFilters -> stringResource(R.string.sessions_count_filtered, matchCount, sessionCount)
            else -> pluralStringResource(R.plurals.sessions_count, sessionCount, sessionCount)
        }

        SessionsTab.TEMPLATES -> if (isLoadingTemplates) {
            ""
        } else {
            pluralStringResource(R.plurals.sessions_templates_count, templates.size, templates.size)
        }

        SessionsTab.CALENDAR -> if (isLoading || calendar.isLoading) {
            formatMonthAndYear(calendar.month)
        } else {
            stringResource(
                R.string.sessions_calendar_heading,
                formatMonthAndYear(calendar.month),
                pluralStringResource(
                    R.plurals.sessions_count,
                    calendar.sessionCount,
                    calendar.sessionCount,
                ),
            )
        }
    }

/** The three tab labels, in the order [SessionsTab] declares them. */
@Composable
internal fun sessionsTabLabels(): List<String> =
    listOf(
        stringResource(R.string.sessions_tab_history),
        stringResource(R.string.sessions_tab_templates),
        stringResource(R.string.sessions_tab_calendar),
    )
