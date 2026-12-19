package com.titan.feature.progression.achievements

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.titan.core.ui.theme.TitanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The achievements shelf, driven by hand-built state with no ViewModel and no Hilt graph, per CONTRIBUTING.md §
 * Screens.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AchievementsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `the grid counts what is held against the catalogue`() {
        setContent(populatedAchievements())

        composeTestRule.onNodeWithText("3 / 6").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a locked achievement is drawn and says only that it is locked`() {
        setContent(populatedAchievements())

        composeTestRule
            .onNodeWithContentDescription("A month-long streak, locked")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `an unlocked achievement is announced with its metal and the day it was earned`() {
        setContent(populatedAchievements())

        composeTestRule
            .onNodeWithContentDescription("First workout logged, unlocked, Bronze, earned Feb 14")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `the top rung of a ladder is gold and the middle one silver`() {
        setContent(AchievementsUiState(entries = unlocked("ten_sessions", "hundred_sessions"), isLoading = false))

        composeTestRule
            .onNodeWithContentDescription("Ten workouts in, unlocked, Silver, earned Feb 14")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("One hundred workouts, unlocked, Gold, earned Feb 15")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `the screen leads with the newest medal`() {
        setContent(populatedAchievements())

        composeTestRule
            .onNodeWithContentDescription("Latest medal, First personal record, unlocked, Bronze, earned Feb 16")
            .assertIsDisplayed()
    }

    @Test
    fun `a held medal can be struck again`() {
        setContent(populatedAchievements())

        composeTestRule
            .onNodeWithContentDescription("First workout logged, unlocked, Bronze, earned Feb 14")
            .performScrollTo()
            .assertHasClickAction()
    }

    @Test
    fun `a locked medal is not pressable`() {
        setContent(populatedAchievements())

        composeTestRule
            .onNodeWithContentDescription("A month-long streak, locked")
            .performScrollTo()
            .assertHasNoClickAction()
    }

    @Test
    fun `a brand-new user sees every achievement, all locked`() {
        setContent(emptyAchievements())

        composeTestRule.onNodeWithText("0 / 6").performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("First workout logged, locked")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a user with no medals is told what strikes the first one`() {
        setContent(emptyAchievements())

        composeTestRule
            .onNodeWithContentDescription("No medals yet. Finish a workout and the first one is struck.")
            .assertIsDisplayed()
    }

    @Test
    fun `the screen says what a milestone is, so it is not mistaken for a quest`() {
        setContent(populatedAchievements())

        composeTestRule
            .onNodeWithText("Permanent unlocks. Unlike quests, they never reset.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `nothing is drawn until the read has answered`() {
        setContent(AchievementsUiState())

        composeTestRule.onNodeWithText("0 / 0").assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription("No medals yet. Finish a workout and the first one is struck.")
            .assertDoesNotExist()
    }

    private fun setContent(state: AchievementsUiState) {
        composeTestRule.setContent {
            TitanTheme {
                AchievementsScreen(state = state, onBack = {})
            }
        }
    }
}
