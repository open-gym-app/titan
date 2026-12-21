package com.titan.feature.history.detail.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.formattedFigures
import com.titan.core.ui.component.reasonText
import com.titan.core.ui.format.formatSet
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R

/**
 * What the next set of this exercise should be, and where that came from. The caller draws nothing for a null
 * suggestion.
 */
@Composable
internal fun NextTargetCard(
    target: LoadSuggestion,
    modifier: Modifier = Modifier,
) {
    val figures = target.formattedFigures()
    val reason = target.reasonText()
    val separator = stringResource(R.string.detail_next_target_basis_separator)
    val basis = target.basis.sets
        .mapNotNull { set -> formatSet(set.weight, set.reps) }
        .joinToString(separator)
    val spoken = stringResource(R.string.detail_next_target_description, figures, reason, basis)

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(TitanTheme.spacing.card)
                .clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            Text(
                text = figures,
                style = TitanTheme.typography.numericLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HairlineDivider(modifier = Modifier.padding(vertical = TitanTheme.spacing.xs))

            Eyebrow(text = stringResource(R.string.detail_next_target_basis))
            Text(
                text = basis,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
