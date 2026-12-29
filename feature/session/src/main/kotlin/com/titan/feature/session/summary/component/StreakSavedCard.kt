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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.StreakShields
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.SummaryStreakSave

/** What a spent streak protection looks like: the streak that survived, and what is left of the month's allowance. */
@Composable
internal fun StreakSavedCard(
    save: SummaryStreakSave,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TitanBadge(
                    text = stringResource(R.string.summary_streak_saved_badge),
                    tone = BadgeTone.ACCENT,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.summary_streak_saved_headline,
                        save.streakWeeks,
                        save.streakWeeks,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StreakShields(
                    remaining = save.protectionsRemaining,
                    allowance = save.allowance,
                    contentDescription = null,
                )
                val exhausted = save.protectionsRemaining == 0
                Eyebrow(
                    text = if (exhausted) {
                        stringResource(R.string.summary_streak_protections_none)
                    } else {
                        pluralStringResource(
                            R.plurals.summary_streak_protections_left,
                            save.protectionsRemaining,
                            save.protectionsRemaining,
                        )
                    },
                    contentDescription = if (exhausted) {
                        pluralStringResource(
                            R.plurals.summary_streak_protections_none_description,
                            save.allowance,
                            save.allowance,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.summary_streak_protections_left_description,
                            save.allowance,
                            save.protectionsRemaining,
                            save.allowance,
                        )
                    },
                )
            }
        }
    }
}
