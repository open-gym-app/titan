package com.titan.core.ui.example

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.github.takahirom.roborazzi.captureRoboImage
import com.titan.core.ui.theme.TitanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The worked hand-written screenshot example. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExampleScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val populated = ExampleUiState(
        title = "Push day",
        items = listOf("Bench press", "Overhead press"),
    )

    @Test
    fun `captures a single row rather than the whole screen`() {
        composeTestRule.setContent {
            TitanTheme {
                ExampleScreen(state = populated, onEvent = {})
            }
        }

        composeTestRule.onNodeWithText("Bench press")
            .captureRoboImage("ExampleScreen_row.png")
    }
}
