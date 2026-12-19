package com.titan.feature.session.summary.component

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.ui.component.BodyDiagram
import com.titan.core.ui.component.MuscleContribution
import com.titan.core.ui.component.MuscleContributionList
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R

/** The figures with the worked muscles lit up, and the same session in bars beside them. */
@Composable
internal fun SessionMusclesCard(
    contributions: List<MuscleContribution>,
    primary: List<MuscleGroup>,
    secondary: List<MuscleGroup>,
    modifier: Modifier = Modifier,
) {
    val shown = contributions.take(MAX_BARS)
    val hidden = contributions.size - shown.size

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BodyDiagram(
                primary = primary,
                secondary = secondary,
                height = DIAGRAM_HEIGHT,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                MuscleContributionList(contributions = shown)
                if (hidden > 0) {
                    Text(
                        text = stringResource(R.string.summary_muscles_more, hidden),
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** How many bars the card draws before it summarises the rest. */
private const val MAX_BARS = 6

/** Shorter than `BodyDiagramDefaults.HEIGHT`, which is sized for a figure standing alone. */
private val DIAGRAM_HEIGHT = 112.dp
