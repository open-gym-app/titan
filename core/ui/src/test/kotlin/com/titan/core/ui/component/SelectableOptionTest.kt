package com.titan.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The two primitives a question asked as a screen is built from: the option card and the rail that says how many
 * questions are left.
 */
@RunWith(RobolectricTestRunner::class)
class SelectableOptionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun `an option draws its name and what it means`() {
        setContent()

        composeTestRule.onNodeWithText(STRENGTH).assertIsDisplayed()
        composeTestRule.onNodeWithText(STRENGTH_DETAIL).assertIsDisplayed()
    }

    @Test
    fun `the chosen one is the selected one, and only it`() {
        setContent(selected = HYPERTROPHY)

        composeTestRule.onNodeWithText(HYPERTROPHY).assertIsSelected()
        composeTestRule.onNodeWithText(STRENGTH).assertIsNotSelected()
    }

    @Test
    fun `each card says its state in words, before its name`() {
        setContent(selected = HYPERTROPHY)

        composeTestRule.onNodeWithText(HYPERTROPHY).assert(hasStateDescription("Selected"))
        composeTestRule.onNodeWithText(STRENGTH).assert(hasStateDescription("Not selected"))
    }

    @Test
    fun `the whole card is the target, not the radio inside it`() {
        setContent()

        composeTestRule.onNodeWithText(STRENGTH_DETAIL).assertHasClickAction().performClick()

        assertEquals(listOf(STRENGTH), clicks)
    }

    @Test
    fun `the rail says nothing, because the counter beside it already does`() {
        composeTestRule.setContent {
            TitanTheme {
                Column {
                    Eyebrow(text = "Step 2 of 4")
                    StepProgress(step = 2, steps = 4)
                }
            }
        }

        composeTestRule.onNodeWithText("STEP 2 OF 4").assertIsDisplayed()

        composeTestRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .assertCountEquals(1)
        composeTestRule.onNodeWithContentDescription("Step 2 of 4").assertIsDisplayed()
        composeTestRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test
    fun `a step outside the flow is clamped rather than rejected`() {
        composeTestRule.setContent {
            TitanTheme {
                Column {
                    StepProgress(step = 9, steps = 4)
                    StepProgress(step = -1, steps = 4)
                }
            }
        }

        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun `a flow with no steps is a programming error, not an empty rail`() {
        val failure = runCatching {
            composeTestRule.setContent { TitanTheme { StepProgress(step = 1, steps = 0) } }
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
    }

    private fun setContent(selected: String = STRENGTH) {
        composeTestRule.setContent {
            TitanTheme {
                Column(modifier = Modifier.selectableGroup()) {
                    SelectableOption(
                        label = STRENGTH,
                        detail = STRENGTH_DETAIL,
                        selected = selected == STRENGTH,
                        onClick = { clicks += STRENGTH },
                    )
                    SelectableOption(
                        label = HYPERTROPHY,
                        detail = HYPERTROPHY_DETAIL,
                        selected = selected == HYPERTROPHY,
                        onClick = { clicks += HYPERTROPHY },
                    )
                }
            }
        }
    }

    private companion object {
        const val STRENGTH = "Strength"
        const val STRENGTH_DETAIL = "Heavy, low reps, long rests"
        const val HYPERTROPHY = "Hypertrophy"
        const val HYPERTROPHY_DETAIL = "Volume and time under tension"
    }
}
