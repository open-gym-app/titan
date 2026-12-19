package com.titan.feature.progression.achievements.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.ui.component.ACHIEVEMENT_MEDAL_SIZE
import com.titan.core.ui.component.AchievementMedal
import com.titan.core.ui.component.rememberMedalCeremony
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.achievements.AchievementEntry
import com.titan.feature.progression.achievements.label
import kotlinx.coroutines.launch

/**
 * The shelf: every milestone in the catalogue as a medal, three to a row. Locked medals are not clickable: an
 * affordance that does nothing is worse than none, and there is nothing to replay before there is something to replay.
 */
@Composable
internal fun MedalShelf(
    entries: List<AchievementEntry>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        entries.chunked(COLUMNS).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                row.forEach { entry ->
                    MedalCell(entry = entry, modifier = Modifier.weight(1f))
                }
                repeat(COLUMNS - row.size) {
                    Column(modifier = Modifier.weight(1f)) {}
                }
            }
        }
    }
}

@Composable
private fun MedalCell(
    entry: AchievementEntry,
    modifier: Modifier = Modifier,
) {
    val name = entry.achievement.label()
    val spoken = entry.spokenState()
    val scope = rememberCoroutineScope()
    val ceremony = rememberMedalCeremony()
    val replayLabel = stringResource(R.string.achievements_replay_action)
    val interactions = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .then(
                if (entry.isUnlocked) {
                    Modifier.clickable(
                        interactionSource = interactions,
                        indication = null,
                        onClickLabel = replayLabel,
                        onClick = { scope.launch { ceremony.play() } },
                    )
                } else {
                    Modifier
                },
            )
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        AchievementMedal(
            tier = entry.tier,
            metric = entry.achievement.metric,
            isUnlocked = entry.isUnlocked,
            size = ACHIEVEMENT_MEDAL_SIZE,
            ceremony = ceremony,
        )

        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            minLines = CAPTION_LINES,
            color = if (entry.isUnlocked) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** The whole cell as one sentence: what it is, whether it is held, its metal, and when it landed. */
@Composable
internal fun AchievementEntry.spokenState(): String {
    if (!isUnlocked) {
        return stringResource(R.string.achievements_locked_description, achievement.label())
    }

    val earnedAt = unlockedAt
    return if (earnedAt == null) {
        stringResource(R.string.achievements_unlocked_description, achievement.label(), tier.label())
    } else {
        stringResource(
            R.string.achievements_unlocked_dated_description,
            achievement.label(),
            tier.label(),
            formatDayAndMonth(earnedAt),
        )
    }
}

/** Three to a row: the six that ship fit on one screen. */
private const val COLUMNS = 3

/** Every caption reserves two lines. */
private const val CAPTION_LINES = 2
