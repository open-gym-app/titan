package com.titan.feature.session.summary

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.titan.core.ui.preview.NamedStates
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.summary.component.AchievementsUnlockedCard

internal class SessionSummaryCelebrationStates :
    NamedStates<SessionSummaryUiState>(
        "xp earned" to previewState(celebration = previewCelebration()),
        "level up" to previewState(celebration = previewLevelUpCelebration()),
        "milestone" to previewState(celebration = previewMilestoneCelebration()),
        "streak saved" to previewState(celebration = previewCelebration(), streakSave = previewStreakSave()),
        "streak saved, none left" to previewState(streakSave = previewStreakSave()),
    )

@Preview(name = "Session summary", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SessionSummaryCelebrationStatesPreview(
    @PreviewParameter(SessionSummaryCelebrationStates::class) state: SessionSummaryUiState,
) {
    PreviewScreen(state, reducedMotion = true)
}

@Preview(name = "Milestones unlocked", showBackground = true)
@Preview(name = "Milestones unlocked - dark", showBackground = true, uiMode = UI_MODE_NIGHT_YES)
@Composable
fun AchievementsUnlockedCardPreview() {
    TitanTheme(reducedMotion = true) {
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
