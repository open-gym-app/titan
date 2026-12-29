package com.titan.feature.progression.quests.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.titan.core.ui.component.ConfettiBurst
import com.titan.core.ui.component.ConfettiStyle
import com.titan.core.ui.component.LevelProgressBar
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.quests.QuestPeriodBoard
import com.titan.feature.progression.quests.heading

/**
 * How a cadence is going, as the card that heads its group: `2 / 4`, and what is left on it. When every quest of the
 * period is banked, the card throws a burst and the score kicks.
 */
@Composable
internal fun QuestPeriodHeader(
    board: QuestPeriodBoard,
    modifier: Modifier = Modifier,
) {
    val heading = board.period.heading()
    val spoken = if (board.isCleared) {
        stringResource(
            R.string.quest_log_period_description_cleared,
            heading,
            board.clearedCount,
            board.total,
        )
    } else {
        pluralStringResource(
            R.plurals.quest_log_period_description,
            board.remainingXp,
            heading,
            board.clearedCount,
            board.total,
            board.remainingXp,
        )
    }

    val reducedMotion = LocalReducedMotion.current

    val fraction by animateFloatAsState(
        targetValue = board.fraction,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = HEADER_BAR_MILLIS),
        label = "period progress",
    )

    val kick = remember { Animatable(1f) }
    LaunchedEffect(board.period, board.isCleared) {
        if (!board.isCleared || reducedMotion) return@LaunchedEffect
        kick.snapTo(CLEARED_KICK)
        kick.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }

    TitanCard(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Box {
            if (board.isCleared) {
                key(board.period) {
                    ConfettiBurst(
                        colors = TitanTheme.celebration.confetti,
                        style = ConfettiStyle.BURST,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(TitanTheme.spacing.card),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.quest_log_period_score,
                            board.clearedCount,
                            board.total,
                        ),
                        style = TitanTheme.typography.numericDisplay,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.graphicsLayer {
                            scaleX = kick.value
                            scaleY = kick.value
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (board.isCleared) {
                                stringResource(R.string.quest_log_period_all_clear)
                            } else {
                                stringResource(R.string.quest_log_period_remaining, board.remainingXp)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                LevelProgressBar(
                    progress = { fraction },
                    contentDescription = spoken,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }
    }
}

private const val HEADER_BAR_MILLIS = 700

/** How large the score snaps before springing back, on a cadence that has just been cleared. */
private const val CLEARED_KICK = 1.35f
