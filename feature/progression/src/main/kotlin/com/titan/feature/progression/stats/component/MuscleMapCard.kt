package com.titan.feature.progression.stats.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.ui.component.BodyDiagram
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.displayName
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/** What the period actually trained: the figures with the worked muscles lit, and the ranking beside them. */
@Composable
fun MuscleMapCard(
    muscles: List<MuscleTraining>,
    modifier: Modifier = Modifier,
) {
    val ranked = muscles.take(VISIBLE_MUSCLES)
    val remaining = muscles.size - ranked.size

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BodyDiagram(
                primary = muscles.filter(MuscleTraining::isPrimary).map(MuscleTraining::muscle),
                secondary = muscles.filterNot(MuscleTraining::isPrimary).map(MuscleTraining::muscle),
                height = DIAGRAM_HEIGHT,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
            ) {
                ranked.forEach { muscle -> MuscleRankRow(muscle = muscle) }
                if (remaining > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.stats_muscles_more, remaining, remaining),
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** One muscle: `Chest` on the left, `18 sets` on the right. */
@Composable
private fun MuscleRankRow(
    muscle: MuscleTraining,
    modifier: Modifier = Modifier,
) {
    val name = muscle.muscle.displayName()
    val sets = pluralStringResource(R.plurals.stats_muscle_sets, muscle.sets, muscle.sets)
    val spoken = stringResource(
        if (muscle.isPrimary) {
            R.string.stats_muscle_description_primary
        } else {
            R.string.stats_muscle_description_secondary
        },
        name,
        sets,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (muscle.isPrimary) FontWeight.Medium else FontWeight.Normal,
            color = if (muscle.isPrimary) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = sets,
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
        )
    }
}

/** How many muscles the ranking shows before it starts counting the rest. */
private const val VISIBLE_MUSCLES = 6

/** Short enough that two figures and a six-row ranking fit across 360dp. */
private val DIAGRAM_HEIGHT = 150.dp
