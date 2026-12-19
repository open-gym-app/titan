package com.titan.feature.home.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.titan.core.ui.component.LevelProgressBar
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.LevelState
import com.titan.feature.home.R

/** Where the user stands, as the first line on the screen: `LVL 14`, the points into it, and a bar under both. */
@Composable
fun LevelHeader(
    level: LevelState,
    modifier: Modifier = Modifier,
) {
    val remaining = (level.xpForLevel - level.xpIntoLevel).coerceAtLeast(0)
    val spoken = pluralStringResource(
        R.plurals.home_level_description,
        remaining,
        level.level,
        remaining,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_level, level.level),
                style = TitanTheme.typography.numeric,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.home_level_progress, level.xpIntoLevel, level.xpForLevel),
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        LevelProgressBar(progress = { level.progress }, contentDescription = spoken)
    }
}
