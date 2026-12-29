package com.titan.feature.session.summary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.summary.component.AchievementsUnlockedCard

@Preview(name = "Session summary - xp earned", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenCelebrationPreview() {
    PreviewScreen(previewState(celebration = previewCelebration()), reducedMotion = true)
}

@Preview(name = "Session summary - level up", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenLevelUpPreview() {
    PreviewScreen(previewState(celebration = previewLevelUpCelebration()), reducedMotion = true)
}

@Preview(name = "Session summary - milestone", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenMilestonePreview() {
    PreviewScreen(previewState(celebration = previewMilestoneCelebration()), reducedMotion = true)
}

@Preview(name = "Session summary - streak saved", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenStreakSavedPreview() {
    PreviewScreen(
        previewState(celebration = previewCelebration(), streakSave = previewStreakSave()),
        reducedMotion = true,
    )
}

@Preview(name = "Session summary - streak saved, none left", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryScreenStreakSpentPreview() {
    PreviewScreen(previewState(streakSave = previewStreakSave()), reducedMotion = true)
}

@Preview(name = "Milestones unlocked", showBackground = true)
@Composable
fun AchievementsUnlockedCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        UnlockedCard()
    }
}

@Preview(name = "Milestones unlocked - dark", showBackground = true)
@Composable
fun AchievementsUnlockedCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        UnlockedCard()
    }
}

@Composable
private fun UnlockedCard() {
    Box(modifier = Modifier.padding(TitanTheme.spacing.screen)) {
        AchievementsUnlockedCard(
            achievements = listOf(
                SummaryAchievement(id = "four_week_streak", xp = 100),
                SummaryAchievement(id = "hundred_sessions", xp = 100),
            ),
        )
    }
}
