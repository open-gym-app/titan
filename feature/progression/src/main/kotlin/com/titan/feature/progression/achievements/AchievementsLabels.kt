package com.titan.feature.progression.achievements

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.gamification.AchievementTier
import com.titan.core.domain.model.Achievement
import com.titan.feature.progression.R

/** The milestone's words. */
@Composable
internal fun Achievement.label(): String =
    when (id) {
        "first_session" -> stringResource(R.string.achievement_first_session)
        "ten_sessions" -> stringResource(R.string.achievement_ten_sessions)
        "hundred_sessions" -> stringResource(R.string.achievement_hundred_sessions)
        "four_week_streak" -> stringResource(R.string.achievement_four_week_streak)
        "twelve_week_streak" -> stringResource(R.string.achievement_twelve_week_streak)
        "first_record" -> stringResource(R.string.achievement_first_record)
        else -> stringResource(R.string.achievement_unknown)
    }

/** The metal's name — `Gold`, `Silver`, `Bronze`. */
@Composable
internal fun AchievementTier.label(): String =
    when (this) {
        AchievementTier.GOLD -> stringResource(R.string.achievements_tier_gold)
        AchievementTier.SILVER -> stringResource(R.string.achievements_tier_silver)
        AchievementTier.BRONZE -> stringResource(R.string.achievements_tier_bronze)
    }
