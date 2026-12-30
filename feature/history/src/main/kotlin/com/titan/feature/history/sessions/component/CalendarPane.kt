package com.titan.feature.history.sessions.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.ui.component.StatChip
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TrainingCalendar
import com.titan.core.ui.format.formatAsLength
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatMonthAndYear
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.sessions.CalendarPage
import java.time.LocalDate

/** The month as a heatmap, with what it added up to under it. */
@Composable
internal fun CalendarPane(
    page: CalendarPage,
    scrollState: ScrollState,
    onDayClick: (LocalDate) -> Unit,
    onMonthChange: (forward: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = TitanTheme.spacing.screen)
            .padding(bottom = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        MonthNavigation(page = page, onMonthChange = onMonthChange)

        TrainingCalendar(
            month = page.month,
            days = page.days,
            today = page.today,
            onDayClick = onDayClick,
        )

        if (page.sessionCount > 0) {
            MonthTotals(page = page)
        } else if (!page.isLoading) {
            Text(
                text = stringResource(R.string.sessions_calendar_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Text(
            text = stringResource(R.string.sessions_calendar_legend),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

/** The month, with a way either side of it. */
@Composable
private fun MonthNavigation(
    page: CalendarPage,
    onMonthChange: (forward: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = { onMonthChange(false) }) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.sessions_calendar_previous),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = formatMonthAndYear(page.month),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(onClick = { onMonthChange(true) }) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = stringResource(R.string.sessions_calendar_next),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the month came to: sessions, time under the bar, volume. */
@Composable
private fun MonthTotals(
    page: CalendarPage,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        ) {
            StatChip(
                value = formatCount(page.sessionCount),
                label = stringResource(R.string.sessions_calendar_stat_sessions),
            )
            StatChip(
                value = page.totalDuration.formatAsLength(),
                label = stringResource(R.string.sessions_calendar_stat_time),
            )
            StatChip(
                value = formatVolumeValue(page.totalVolume),
                label = LocalUnitSystem.current.weightSuffix,
            )
        }
    }
}
