package com.titan.feature.home.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.domain.model.Quest
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.domain.model.QuestProgress
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.LevelProgressBar
import com.titan.core.ui.component.QUEST_MARK_COMPACT_SIZE
import com.titan.core.ui.component.QuestMark
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.QuestSummary
import com.titan.feature.home.R

/** What is left to clear this week, on the screen the app opens on. */
@Composable
internal fun QuestSection(
    quests: QuestSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        SectionHeading(
            text = stringResource(R.string.home_quests_heading),
            trailing = {
                Text(
                    text = stringResource(
                        R.string.home_quests_score,
                        quests.clearedThisPeriod,
                        quests.totalThisPeriod,
                    ),
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        val openBoard = stringResource(
            R.string.home_quests_open_board_description,
            quests.clearedThisPeriod,
            quests.totalThisPeriod,
        )

        TitanCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        ) {
            Column(
                modifier = Modifier.padding(TitanTheme.spacing.card),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                if (quests.isCleared) {
                    ClearedRow(period = quests.period)
                } else {
                    quests.next.forEachIndexed { index, row ->
                        QuestPreviewRow(row = row)
                        if (index != quests.next.lastIndex) {
                            HairlineDivider()
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clearAndSetSemantics { contentDescription = openBoard },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_quests_open_board),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** One quest, compact: its mark, what it asks, how far along, and a slim bar. */
@Composable
private fun QuestPreviewRow(
    row: QuestProgress,
    modifier: Modifier = Modifier,
) {
    val name = row.quest.label()
    val counts = stringResource(
        R.string.home_quests_progress,
        formatQuestFigure(metric = row.quest.metric, value = row.progress),
        formatQuestFigure(metric = row.quest.metric, value = row.quest.target),
    )
    val spoken = stringResource(R.string.home_quests_description, name, counts)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuestMark(metric = row.quest.metric, size = QUEST_MARK_COMPACT_SIZE)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = counts,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LevelProgressBar(
                progress = { row.fraction },
                contentDescription = spoken,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
    }
}

/** Everything cleared: the one state where the card congratulates. */
@Composable
private fun ClearedRow(
    period: QuestPeriod,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier.fillMaxWidth(),
        text = stringResource(
            when (period) {
                QuestPeriod.WEEKLY -> R.string.home_quests_all_clear_weekly
                QuestPeriod.MONTHLY -> R.string.home_quests_all_clear_monthly
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/** The quest's words, by id. */
@Composable
private fun Quest.label(): String =
    when (id) {
        "weekly_sessions" -> stringResource(R.string.quest_weekly_sessions)
        "weekly_sessions_plus" -> stringResource(R.string.quest_weekly_sessions_plus)
        "weekly_record" -> stringResource(R.string.quest_weekly_record)
        "weekly_volume" -> stringResource(R.string.quest_weekly_volume)
        "monthly_sessions" -> stringResource(R.string.quest_monthly_sessions)
        "monthly_records" -> stringResource(R.string.quest_monthly_records)
        "monthly_volume" -> stringResource(R.string.quest_monthly_volume)
        else -> stringResource(R.string.quest_unknown)
    }

/** One of a quest's two figures, in the unit its metric is read in. */
@Composable
private fun formatQuestFigure(
    metric: QuestMetric,
    value: Long,
): String =
    when (metric) {
        QuestMetric.SESSIONS_FINISHED, QuestMetric.RECORDS_BROKEN -> formatCount(value)
        QuestMetric.VOLUME_MILLIGRAMS -> formatVolumeValue(value)
    }
