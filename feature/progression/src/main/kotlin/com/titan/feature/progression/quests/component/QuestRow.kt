package com.titan.feature.progression.quests.component

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.domain.model.QuestProgress
import com.titan.core.ui.component.LevelProgressBar
import com.titan.core.ui.component.QuestMark
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.PillShape
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.quests.formatQuestFigure
import com.titan.feature.progression.quests.label

/** One quest still to clear: its mark, what it asks, how far along, and what it pays. */
@Composable
internal fun QuestRow(
    row: QuestProgress,
    modifier: Modifier = Modifier,
) {
    val name = row.quest.label()
    val counts = stringResource(
        R.string.quest_log_quest_progress,
        formatQuestFigure(metric = row.quest.metric, value = row.progress),
        formatQuestFigure(metric = row.quest.metric, value = row.quest.target),
    )
    val spoken = stringResource(R.string.quest_log_quest_description, name, counts, row.quest.xpReward)

    val reducedMotion = LocalReducedMotion.current
    val fraction by animateFloatAsState(
        targetValue = row.fraction,
        animationSpec = questBarSpec(reducedMotion),
        label = "quest progress",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = TitanTheme.spacing.md)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        QuestMark(metric = row.quest.metric)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                RewardPill(xp = row.quest.xpReward)
            }

            LevelProgressBar(
                progress = { fraction },
                contentDescription = spoken,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            Text(
                text = counts,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A quest already banked this period: the same mark gone neutral, the name, and what it paid. */
@Composable
internal fun ClearedQuestRow(
    row: QuestProgress,
    modifier: Modifier = Modifier,
) {
    val name = row.quest.label()
    val spoken = stringResource(R.string.quest_log_quest_description_done, name, row.quest.xpReward)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = TitanTheme.spacing.sm)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuestMark(metric = row.quest.metric, isComplete = true)

        Text(
            modifier = Modifier.weight(1f),
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = stringResource(R.string.quest_log_quest_reward, row.quest.xpReward),
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What a quest pays, as an outlined pill. */
@Composable
private fun RewardPill(
    xp: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(R.string.quest_log_quest_reward, xp),
        style = TitanTheme.typography.numericSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .border(
                width = HAIRLINE_WIDTH,
                color = MaterialTheme.colorScheme.primary,
                shape = PillShape,
            )
            .padding(
                horizontal = TitanTheme.spacing.md,
                vertical = TitanTheme.spacing.xs,
            ),
    )
}

/** How a quest's bar travels to its value. */
private fun questBarSpec(reducedMotion: Boolean): AnimationSpec<Float> =
    if (reducedMotion) snap() else tween(durationMillis = QUEST_BAR_MILLIS)

private const val QUEST_BAR_MILLIS = 700
