package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.format.formatVolume
import com.titan.core.ui.theme.PillShape
import com.titan.core.ui.theme.TitanTheme

/**
 * One muscle's share of a session's work, as a bar reads it.
 *
 * @property muscle the group.
 * @property volume attributed volume in milligram-reps, as the calculator returns it.
 * @property share this muscle's volume over the top muscle's, in `0f..1f`.
 * @property isPrimary whether any of the session's exercises worked it as a prime mover.
 */
@Immutable
data class MuscleContribution(
    val muscle: MuscleGroup,
    val volume: Long,
    val share: Float,
    val isPrimary: Boolean,
)

/**
 * Turn `MuscleVolumeCalculator`'s output into rows a screen can draw.
 *
 * @param volumeByMuscle the calculator's map, already ordered highest first.
 * @param primaryMuscleIds the ids of the groups worked as a prime mover by any exercise in the window.
 */
fun muscleContributions(
    volumeByMuscle: Map<MuscleGroup, Long>,
    primaryMuscleIds: Set<Long>,
): List<MuscleContribution> {
    val top = volumeByMuscle.values.firstOrNull() ?: return emptyList()

    return volumeByMuscle.entries.map { (muscle, volume) ->
        MuscleContribution(
            muscle = muscle,
            volume = volume,
            share = if (top <= 0L) 1f else (volume.toFloat() / top).coerceIn(0f, 1f),
            isPrimary = muscle.id in primaryMuscleIds,
        )
    }
}

/** The muscles a session worked, as a descending stack of bars. */
@Composable
fun MuscleContributionList(
    contributions: List<MuscleContribution>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        contributions.forEach { contribution ->
            MuscleContributionRow(contribution = contribution, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** One row: `Chest` and `1,850 kg` on a line, the bar under them. */
@Composable
fun MuscleContributionRow(
    contribution: MuscleContribution,
    modifier: Modifier = Modifier,
) {
    val name = contribution.muscle.displayName()
    val volume = formatVolume(contribution.volume)
    val spoken = stringResource(
        if (contribution.isPrimary) {
            R.string.muscle_contribution_description_primary
        } else {
            R.string.muscle_contribution_description_secondary
        },
        name,
        volume,
    )

    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = volume,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        MuscleContributionBar(share = contribution.share, isPrimary = contribution.isPrimary)
    }
}

/** The bar itself: a track the width of the row, filled to [share]. */
@Composable
private fun MuscleContributionBar(
    share: Float,
    isPrimary: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .background(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = PillShape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(share.coerceAtLeast(MIN_VISIBLE_SHARE))
                .fillMaxHeight()
                .background(
                    color = if (isPrimary) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = PillShape,
                ),
        )
    }
}

/** Thin enough to read as a rule. */
private val BAR_HEIGHT: Dp = 4.dp

/** The smallest share drawn as a bar. */
private const val MIN_VISIBLE_SHARE = 0.02f

// Previews

private fun previewMuscle(
    id: Long,
    name: String,
) = MuscleGroup(id = id, name = name)

/** A push day's attributed volume, in milligram-reps, ordered as the calculator returns it. */
private const val PREVIEW_CHEST = 2_480_000_000L
private const val PREVIEW_SHOULDERS = 1_960_000_000L
private const val PREVIEW_TRICEPS = 1_240_000_000L
private const val PREVIEW_ABS = 420_000_000L

private const val PREVIEW_CHEST_ID = 1L
private const val PREVIEW_SHOULDERS_ID = 2L
private const val PREVIEW_TRICEPS_ID = 3L
private const val PREVIEW_ABS_ID = 4L

private fun previewContributions(): List<MuscleContribution> =
    muscleContributions(
        volumeByMuscle = linkedMapOf(
            previewMuscle(PREVIEW_CHEST_ID, "CHEST") to PREVIEW_CHEST,
            previewMuscle(PREVIEW_SHOULDERS_ID, "SHOULDERS") to PREVIEW_SHOULDERS,
            previewMuscle(PREVIEW_TRICEPS_ID, "TRICEPS") to PREVIEW_TRICEPS,
            previewMuscle(PREVIEW_ABS_ID, "ABDOMINALS") to PREVIEW_ABS,
        ),
        primaryMuscleIds = setOf(PREVIEW_CHEST_ID, PREVIEW_SHOULDERS_ID),
    )

@Preview(name = "Muscle contribution", widthDp = 360)
@Composable
fun MuscleContributionListPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MuscleContributionCatalogue()
    }
}

@Preview(name = "Muscle contribution, dark", widthDp = 360)
@Composable
fun MuscleContributionListDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        MuscleContributionCatalogue()
    }
}

@Composable
private fun MuscleContributionCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        SectionHeading(text = stringResource(R.string.body_muscles_worked))
        MuscleContributionList(contributions = previewContributions())
    }
}
