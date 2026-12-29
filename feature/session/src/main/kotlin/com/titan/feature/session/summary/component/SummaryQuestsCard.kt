package com.titan.feature.session.summary.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.QuestMetric
import com.titan.core.domain.model.QuestPeriod
import com.titan.core.ui.component.QUEST_MARK_COMPACT_SIZE
import com.titan.core.ui.component.QuestMark
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.SummaryQuest

/** The quests this workout cleared, one row each. */
@Composable
internal fun SummaryQuestsCard(
    quests: List<SummaryQuest>,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            quests.forEachIndexed { index, quest ->
                QuestClearedRow(quest = quest, index = index)
            }
        }
    }
}

@Composable
private fun QuestClearedRow(
    quest: SummaryQuest,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current

    var target by rememberSaveable(quest.id) { mutableFloatStateOf(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(quest.id) { target = 1f }

    val entrance by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else ENTRANCE_MILLIS,
            delayMillis = if (reducedMotion) 0 else index * STAGGER_MILLIS,
        ),
        label = "quest cleared",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance
                translationY = (1f - entrance) * ENTRANCE_RISE.toPx()
            },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuestMark(
            metric = quest.metric(),
            isComplete = true,
            size = QUEST_MARK_COMPACT_SIZE,
            modifier = Modifier.graphicsLayer {
                val pop = MARK_OVERSHOOT * entrance * (1f - entrance) * OVERSHOOT_GAIN
                scaleX = entrance + pop
                scaleY = entrance + pop
            },
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = quest.title(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = quest.cadence(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = stringResource(R.string.summary_xp_source_amount, quest.xp),
            style = TitanTheme.typography.numericSmall,
            color = TitanTheme.celebration.xp,
        )
    }
}

/** The quest's words, by id. */
@Composable
private fun SummaryQuest.title(): String =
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

/** Which deadline was met. */
@Composable
private fun SummaryQuest.cadence(): String =
    when (period) {
        QuestPeriod.WEEKLY -> stringResource(R.string.summary_quest_weekly)
        QuestPeriod.MONTHLY -> stringResource(R.string.summary_quest_monthly)
    }

/** What the quest counted, for its mark. */
private fun SummaryQuest.metric(): QuestMetric =
    when {
        id.endsWith("record") || id.endsWith("records") -> QuestMetric.RECORDS_BROKEN
        id.endsWith("volume") -> QuestMetric.VOLUME_MILLIGRAMS
        else -> QuestMetric.SESSIONS_FINISHED
    }

/** How long one row takes to arrive. */
private const val ENTRANCE_MILLIS = 380

/** How far behind the row above each one starts. */
private const val STAGGER_MILLIS = 110

/** How far a row rises into place. */
private val ENTRANCE_RISE: Dp = 12.dp

/** How far past its size the tick swells at the peak of its arrival, before settling. */
private const val MARK_OVERSHOOT = 0.35f

/** `t * (1 - t)` peaks at 0.25. */
private const val OVERSHOOT_GAIN = 4f
