package com.titan.feature.home.component

import androidx.compose.foundation.clickable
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
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.WeekStrip
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.R
import com.titan.feature.home.WeekState

/**
 * The week so far: seven days, and what they add up to.
 *
 * @param onClick the card was tapped.
 */
@Composable
fun WeekSection(
    week: WeekState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        SectionHeading(text = stringResource(R.string.home_week_heading))

        TitanCard {
            Column(
                modifier = Modifier
                    .clickable(
                        onClickLabel = stringResource(R.string.home_week_open),
                        onClick = onClick,
                    )
                    .padding(TitanTheme.spacing.card),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            ) {
                WeekStrip(days = week.days)
                HairlineDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.home_week_sessions,
                            week.sessionCount,
                            week.sessionCount,
                        ),
                        style = TitanTheme.typography.numeric,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    week.streak?.let { streak ->
                        Text(
                            text = pluralStringResource(R.plurals.home_week_streak, streak, streak),
                            style = TitanTheme.typography.numeric,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
