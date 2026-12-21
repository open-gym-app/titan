package com.titan.core.ui.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The worked behaviour-test example. */
@RunWith(RobolectricTestRunner::class)
class ExampleScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<ExampleEvent>()

    private fun setScreen(state: ExampleUiState) {
        composeTestRule.setContent {
            TitanTheme {
                ExampleScreen(state = state, onEvent = events::add)
            }
        }
    }

    @Test
    fun `renders every item in the state`() {
        setScreen(ExampleUiState(title = "Push day", items = listOf("Bench press", "Overhead press")))

        composeTestRule.onNodeWithText("Push day").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bench press").assertIsDisplayed()
        composeTestRule.onNodeWithText("Overhead press").assertIsDisplayed()
    }

    @Test
    fun `shows the empty message when there are no items`() {
        setScreen(ExampleUiState(title = "Push day", items = emptyList()))

        composeTestRule.onNodeWithText(EXAMPLE_EMPTY_MESSAGE).assertIsDisplayed()
    }

    @Test
    fun `emits ItemClicked with the item that was tapped`() {
        setScreen(ExampleUiState(title = "Push day", items = listOf("Bench press", "Overhead press")))

        composeTestRule.onNodeWithText("Overhead press").performClick()

        assertEquals(listOf(ExampleEvent.ItemClicked("Overhead press")), events)
    }

    @Test
    fun `negative - renders no item text when the state is empty`() {
        setScreen(ExampleUiState(title = "Push day", items = emptyList()))

        composeTestRule.onAllNodesWithText("Bench press").assertCountEquals(0)
        assertEquals(emptyList<ExampleEvent>(), events)
    }
}
