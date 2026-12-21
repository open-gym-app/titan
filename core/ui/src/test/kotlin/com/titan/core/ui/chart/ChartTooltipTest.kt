package com.titan.core.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.titan.core.ui.theme.TitanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a chart says when a mark is touched. */
@RunWith(RobolectricTestRunner::class)
class ChartTooltipTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `touching a bar says which session it was and what it was worth`() {
        composeTestRule.setContent {
            TitanTheme { volumeCard(previewPeaked()) }
        }

        composeTestRule.onNodeWithText(MIDDLE_BAR).assertDoesNotExist()

        plot().performTouchInput { click() }

        composeTestRule.onNodeWithText(MIDDLE_BAR).assertIsDisplayed()
        composeTestRule.onNodeWithText(MIDDLE_BAR_PERIOD).assertIsDisplayed()
    }

    @Test
    fun `touching the same bar again puts the tooltip away`() {
        composeTestRule.setContent {
            TitanTheme { volumeCard(previewPeaked()) }
        }

        plot().performTouchInput { click() }
        composeTestRule.onNodeWithText(MIDDLE_BAR).assertIsDisplayed()

        plot().performTouchInput { click() }

        composeTestRule.onNodeWithText(MIDDLE_BAR).assertDoesNotExist()
    }

    @Test
    fun `a new series closes the tooltip rather than leaving it on whatever is now mark five`() {
        var entries by mutableStateOf(previewPeaked())
        composeTestRule.setContent {
            TitanTheme { volumeCard(entries) }
        }

        plot().performTouchInput { click() }
        composeTestRule.onNodeWithText(MIDDLE_BAR).assertIsDisplayed()

        entries = previewRising()

        composeTestRule.onNodeWithText(MIDDLE_BAR).assertDoesNotExist()
    }

    /** The plot, found by the sentence it announces itself with. */
    private fun plot() = composeTestRule.onNodeWithContentDescription("$LABEL, ", substring = true)

    /** The volume card as the exercise screen builds it: bars, from zero, with a value axis. */
    @Composable
    private fun volumeCard(entries: List<ChartEntry>) {
        ChartCard(
            label = LABEL,
            entries = entries,
            scale = ChartScale.BAR,
            formatValue = ::previewFormat,
        )
    }

    private companion object {
        const val LABEL = "Volume per session"

        /** The fifth of `previewPeaked`'s eight bars. */
        const val MIDDLE_BAR = "11,300 kg"
        const val MIDDLE_BAR_PERIOD = "MAR"
    }
}
