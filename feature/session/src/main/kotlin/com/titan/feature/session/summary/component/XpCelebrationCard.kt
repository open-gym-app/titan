package com.titan.feature.session.summary.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.titan.core.ui.component.ConfettiBurst
import com.titan.core.ui.component.CountUpNumber
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.LevelCeremony
import com.titan.core.ui.component.LevelProgressBar
import com.titan.core.ui.component.LevelSweep
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.rememberLevelSweep
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.SummaryCelebration
import com.titan.feature.session.summary.XpSource
import com.titan.feature.session.summary.XpSourceKind
import kotlin.math.roundToInt

/** What the workout paid: the points, the level they moved, and what earned them. */
@Composable
internal fun XpCelebrationCard(
    celebration: SummaryCelebration,
    modifier: Modifier = Modifier,
) {
    val sweep = rememberLevelSweep(
        fromLevel = celebration.levelBefore,
        fromFraction = celebration.levelProgressBefore,
        toLevel = celebration.level,
        toFraction = celebration.levelProgress,
    )

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column {
            if (celebration.leveledUp) {
                LevelUpBanner(sweep = sweep)
            }

            Column(
                modifier = Modifier.padding(TitanTheme.spacing.card),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            ) {
                XpEarned(xp = celebration.xpAwarded)

                LevelStanding(celebration = celebration, sweep = sweep)

                if (celebration.sources.isNotEmpty()) {
                    HairlineDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
                        celebration.sources.forEach { source -> XpSourceRow(source = source) }
                    }
                }
            }
        }
    }
}

/** The crossing, as a filled band across the top of the card. */
@Composable
private fun LevelUpBanner(
    sweep: LevelSweep,
    modifier: Modifier = Modifier,
) {
    val celebrationColors = TitanTheme.celebration

    val kick = remember { Animatable(1f) }
    LaunchedEffect(sweep.crossings) {
        if (sweep.crossings == 0) return@LaunchedEffect
        kick.snapTo(sweep.ceremony.kick)
        kick.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(
                MaterialTheme.shapes.medium.copy(
                    bottomStart = CornerSize(0.dp),
                    bottomEnd = CornerSize(0.dp),
                ),
            )
            .background(
                Brush.horizontalGradient(
                    listOf(celebrationColors.levelUp, celebrationColors.levelUpEdge),
                ),
            ),
    ) {
        if (sweep.crossings > 0) {
            key(sweep.crossings) {
                ConfettiBurst(
                    colors = celebrationColors.confetti,
                    pieceCount = sweep.ceremony.confettiPieces,
                    style = sweep.ceremony.confettiStyle,
                    seed = sweep.crossings,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.card),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Eyebrow(
                text = stringResource(
                    if (sweep.ceremony == LevelCeremony.MILESTONE) {
                        R.string.summary_level_milestone
                    } else {
                        R.string.summary_level_up
                    },
                ),
                color = celebrationColors.onLevelUp,
            )
            Text(
                text = stringResource(R.string.summary_level_number, sweep.level),
                style = TitanTheme.typography.numericDisplay,
                color = celebrationColors.onLevelUp,
                modifier = Modifier.graphicsLayer {
                    scaleX = kick.value
                    scaleY = kick.value
                },
            )
        }
    }
}

/** The points, counted up, with the unit set beside them. */
@Composable
private fun XpEarned(
    xp: Int,
    modifier: Modifier = Modifier,
) {
    val resources = LocalContext.current.resources

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            CountUpNumber(
                value = xp,
                contentDescription = pluralStringResource(R.plurals.summary_xp_earned_description, xp, xp),
                style = TitanTheme.typography.numericDisplay,
                color = TitanTheme.celebration.xp,
                format = { resources.getString(R.string.summary_xp_source_amount, it) },
            )
            Text(
                text = stringResource(R.string.summary_xp_unit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = TitanTheme.spacing.xs, bottom = TitanTheme.spacing.xs)
                    .clearAndSetSemantics { },
            )
        }
    }
}

/** Where the user stands, as the sweep counts them there. */
@Composable
private fun LevelStanding(
    celebration: SummaryCelebration,
    sweep: LevelSweep,
    modifier: Modifier = Modifier,
) {
    val remaining = celebration.xpForLevel - celebration.xpIntoLevel
    val width by remember(sweep, celebration) {
        derivedStateOf { celebration.xpForLevel(sweep.level) }
    }
    val into by remember(sweep, celebration) {
        derivedStateOf { (sweep.fraction.value * width).roundToInt() }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.summary_level_number, sweep.level),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.summary_level_progress, into, width),
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LevelProgressBar(
            progress = { sweep.fraction.value },
            contentDescription = pluralStringResource(
                R.plurals.summary_level_progress_description,
                remaining,
                celebration.level,
                remaining,
            ),
            color = TitanTheme.celebration.xp,
            trackColor = TitanTheme.celebration.xpTrack,
        )
    }
}

/** One line of the breakdown: what happened, how much of it, and what it paid. */
@Composable
private fun XpSourceRow(
    source: XpSource,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = source.label(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.summary_xp_source_amount, source.xp),
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The breakdown line's words — `12 sets`, `a record`. */
@Composable
private fun XpSource.label(): String =
    when (kind) {
        XpSourceKind.SETS -> pluralStringResource(R.plurals.summary_xp_source_sets, count, count)

        XpSourceKind.SESSION -> stringResource(R.string.summary_xp_source_session)

        XpSourceKind.RECORDS -> pluralStringResource(R.plurals.summary_xp_source_records, count, count)

        XpSourceKind.ACHIEVEMENTS ->
            pluralStringResource(R.plurals.summary_xp_source_achievements, count, count)

        XpSourceKind.QUESTS -> pluralStringResource(R.plurals.summary_xp_source_quests, count, count)
    }
