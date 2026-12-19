package com.titan.feature.progression.quests.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.UserProgress
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.StreakFlame
import com.titan.core.ui.component.StreakShields
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.core.ui.R as CoreR

/**
 * The streak: how many weeks running the user has met their weekly goal, whether that is the best it has been, and
 * where this week stands against the goal.
 */
@Composable
internal fun StreakCard(
    progress: UserProgress,
    isLive: Boolean,
    isOnBest: Boolean,
    protection: StreakProtection,
    sessionsThisWeek: Int,
    isWeekGoalMet: Boolean,
    weeklyGoal: Int,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            Eyebrow(text = stringResource(R.string.quest_log_streak_heading))

            if (progress.currentStreak == 0 || !isLive) {
                NoStreak()
            } else {
                Streak(progress = progress, isOnBest = isOnBest)
            }

            ThisWeek(sessions = sessionsThisWeek, goal = weeklyGoal, met = isWeekGoalMet)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Protection(protection = protection)
        }
    }
}

/** The allowance: what it is called, how many are left, and a mark for each. */
@Composable
private fun Protection(protection: StreakProtection) {
    val remaining = protection.remaining.coerceIn(0, StreakProtection.MONTHLY_ALLOWANCE)
    val label = stringResource(R.string.quest_log_protection_label)
    val left = if (remaining == 0) {
        stringResource(R.string.quest_log_protection_none)
    } else {
        pluralStringResource(R.plurals.quest_log_protection_left, remaining, remaining)
    }
    val spoken = if (remaining == 0) {
        pluralStringResource(
            R.plurals.quest_log_protection_none_description,
            StreakProtection.MONTHLY_ALLOWANCE,
            StreakProtection.MONTHLY_ALLOWANCE,
        )
    } else {
        pluralStringResource(
            R.plurals.quest_log_protection_description,
            StreakProtection.MONTHLY_ALLOWANCE,
            remaining,
            StreakProtection.MONTHLY_ALLOWANCE,
        )
    }

    val clauses = listOf(label, spoken).joinToString(stringResource(CoreR.string.spoken_separator))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = clauses },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StreakShields(
            remaining = remaining,
            allowance = StreakProtection.MONTHLY_ALLOWANCE,
            contentDescription = null,
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = left,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Streak(
    progress: UserProgress,
    isOnBest: Boolean,
) {
    val weeks = pluralStringResource(
        R.plurals.quest_log_streak_weeks,
        progress.currentStreak,
        progress.currentStreak,
    )
    val best = pluralStringResource(
        R.plurals.quest_log_streak_best,
        progress.longestStreak,
        progress.longestStreak,
    )
    val personalBest = stringResource(R.string.quest_log_streak_personal_best)
    val clauses = listOf(weeks, if (isOnBest) personalBest else best)
        .joinToString(stringResource(CoreR.string.spoken_separator))

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = clauses },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StreakFlame()

            Text(
                text = weeks,
                style = TitanTheme.typography.numericLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (isOnBest) {
            TitanBadge(text = personalBest, tone = BadgeTone.ACCENT)
        } else {
            Text(
                text = best,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The week in progress against the goal, or that the goal is met. */
@Composable
private fun ThisWeek(
    sessions: Int,
    goal: Int,
    met: Boolean,
) {
    Text(
        text = if (met) {
            stringResource(R.string.quest_log_week_met)
        } else {
            pluralStringResource(R.plurals.quest_log_week_progress, goal, sessions, goal)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NoStreak() {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
        Text(
            text = stringResource(R.string.quest_log_streak_none),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.quest_log_streak_none_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
