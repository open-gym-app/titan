package com.titan.feature.progression.achievements.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.domain.gamification.AchievementTier
import com.titan.core.domain.model.AchievementMetric
import com.titan.core.ui.component.ACHIEVEMENT_MEDAL_HERO_SIZE
import com.titan.core.ui.component.AchievementMedal
import com.titan.core.ui.component.ConfettiBurst
import com.titan.core.ui.component.ConfettiStyle
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.rememberMedalCeremony
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.achievements.AchievementEntry
import com.titan.feature.progression.achievements.label
import kotlinx.coroutines.launch
import com.titan.core.ui.R as CoreR

/** The newest medal, struck again as the screen opens. */
@Composable
internal fun LatestMedalCard(
    entry: AchievementEntry,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val ceremony = rememberMedalCeremony(autoPlay = true)
    val spoken = stringResource(R.string.achievements_latest_eyebrow) + ", " + entry.spokenState()
    val replayLabel = stringResource(R.string.achievements_replay_action)
    val interactions = remember { MutableInteractionSource() }

    TitanCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactions,
                indication = null,
                onClickLabel = replayLabel,
                onClick = { scope.launch { ceremony.play() } },
            )
            .clearAndSetSemantics { contentDescription = spoken },
        accented = true,
    ) {
        Box(contentAlignment = Alignment.Center) {
            key(ceremony.plays) {
                ConfettiBurst(
                    colors = TitanTheme.celebration.confetti,
                    style = ConfettiStyle.BURST,
                    modifier = Modifier.matchParentSize(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(TitanTheme.spacing.card),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
            ) {
                Eyebrow(text = stringResource(R.string.achievements_latest_eyebrow))

                AchievementMedal(
                    tier = entry.tier,
                    metric = entry.achievement.metric,
                    isUnlocked = true,
                    size = ACHIEVEMENT_MEDAL_HERO_SIZE,
                    ceremony = ceremony,
                )

                Text(
                    text = entry.achievement.label(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                entry.unlockedAt?.let { earnedAt ->
                    Text(
                        text = stringResource(
                            R.string.achievements_latest_meta,
                            entry.tier.label(),
                            formatDayAndMonth(earnedAt),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The hero before there is one: a blank disc, and the one sentence that fills it. */
@Composable
internal fun NoMedalsYetCard(modifier: Modifier = Modifier) {
    val title = stringResource(R.string.achievements_none_title)
    val body = stringResource(R.string.achievements_none_body)
    val spoken = stringResource(CoreR.string.title_and_body_description, title, body)

    TitanCard(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.card),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            AchievementMedal(
                tier = AchievementTier.BRONZE,
                metric = AchievementMetric.SESSIONS_FINISHED,
                isUnlocked = false,
                size = ACHIEVEMENT_MEDAL_HERO_SIZE,
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
