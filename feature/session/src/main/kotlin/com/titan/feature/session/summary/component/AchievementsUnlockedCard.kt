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
import com.titan.core.domain.gamification.AchievementTier
import com.titan.core.domain.gamification.Achievements
import com.titan.core.domain.gamification.tier
import com.titan.core.domain.model.AchievementMetric
import com.titan.core.ui.component.ACHIEVEMENT_MEDAL_COMPACT_SIZE
import com.titan.core.ui.component.AchievementMedal
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.rememberMedalCeremony
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.SummaryAchievement

/** The milestones this session unlocked, one row each, each medal struck as the recap opens. */
@Composable
internal fun AchievementsUnlockedCard(
    achievements: List<SummaryAchievement>,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            achievements.forEach { achievement ->
                AchievementRow(achievement = achievement)
            }
        }
    }
}

@Composable
private fun AchievementRow(
    achievement: SummaryAchievement,
    modifier: Modifier = Modifier,
) {
    val title = achievement.title()
    val celebrationColors = TitanTheme.celebration
    val catalogued = Achievements.ALL.firstOrNull { it.id == achievement.id }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AchievementMedal(
            tier = catalogued?.tier() ?: AchievementTier.BRONZE,
            metric = catalogued?.metric ?: AchievementMetric.RECORDS_BROKEN,
            isUnlocked = true,
            size = ACHIEVEMENT_MEDAL_COMPACT_SIZE,
            ceremony = rememberMedalCeremony(autoPlay = true),
        )

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = stringResource(R.string.summary_xp_source_amount, achievement.xp),
            style = TitanTheme.typography.numericSmall,
            color = celebrationColors.xp,
        )
    }
}

/** The milestone's words, by id. */
@Composable
private fun SummaryAchievement.title(): String =
    when (id) {
        "first_session" -> stringResource(R.string.achievement_first_session)
        "ten_sessions" -> stringResource(R.string.achievement_ten_sessions)
        "hundred_sessions" -> stringResource(R.string.achievement_hundred_sessions)
        "four_week_streak" -> stringResource(R.string.achievement_four_week_streak)
        "twelve_week_streak" -> stringResource(R.string.achievement_twelve_week_streak)
        "first_record" -> stringResource(R.string.achievement_first_record)
        else -> stringResource(R.string.achievement_unknown)
    }
