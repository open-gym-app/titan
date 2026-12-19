package com.titan.feature.progression.stats.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.titan.core.ui.component.IconTile
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.test.TitanTestTags
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/** The five ways out of the hub. */
@Composable
fun ExploreSection(
    actions: StatsExploreActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        SectionHeading(
            text = stringResource(R.string.stats_explore_heading),
            modifier = Modifier.padding(bottom = TitanTheme.spacing.xs),
        )
        ExploreRow(
            icon = Icons.Outlined.EmojiEvents,
            title = stringResource(R.string.explore_records_title),
            caption = stringResource(R.string.explore_records_caption),
            onClick = actions.onOpenRecords,
        )
        ExploreRow(
            icon = Icons.AutoMirrored.Outlined.ShowChart,
            title = stringResource(R.string.explore_exercise_title),
            caption = stringResource(R.string.explore_exercise_caption),
            onClick = actions.onOpenExerciseProgression,
            modifier = Modifier.testTag(TitanTestTags.STATS_EXPLORE_EXERCISE),
        )
        ExploreRow(
            icon = Icons.Outlined.Shield,
            title = stringResource(R.string.explore_quests_title),
            caption = stringResource(R.string.explore_quests_caption),
            onClick = actions.onOpenQuestLog,
        )
        ExploreRow(
            icon = Icons.Outlined.MonitorWeight,
            title = stringResource(R.string.explore_measurements_title),
            caption = stringResource(R.string.explore_measurements_caption),
            onClick = actions.onOpenMeasurements,
        )
        ExploreRow(
            icon = Icons.Outlined.CalendarMonth,
            title = stringResource(R.string.explore_calendar_title),
            caption = stringResource(R.string.explore_calendar_caption),
            onClick = actions.onOpenCalendar,
        )
    }
}

/** One row: a mark, a name, a line saying what is behind it, and a chevron. */
@Composable
private fun ExploreRow(
    icon: ImageVector,
    title: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TitanCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { }
                .padding(
                    horizontal = TitanTheme.spacing.xl,
                    vertical = TitanTheme.spacing.lg,
                ),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = icon,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                container = MaterialTheme.colorScheme.surfaceContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = caption,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/** Where each explore row goes. */
data class StatsExploreActions(
    /** The personal-record list. */
    val onOpenRecords: () -> Unit,
    /** Per-exercise progression, which reads over the same shared timeframe. */
    val onOpenExerciseProgression: () -> Unit,
    /** The quest log. */
    val onOpenQuestLog: () -> Unit,
    /** Body measurements. */
    val onOpenMeasurements: () -> Unit,
    /** The training calendar. */
    val onOpenCalendar: () -> Unit,
)
