package com.titan.core.ui.component

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The settings rows, as a screen reader meets them. */
@RunWith(RobolectricTestRunner::class)
class PreferenceRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `a picker row announces its value as its state, once`() {
        var clicks = 0
        composeTestRule.setContent {
            TitanTheme { PreferenceRow(label = "Theme", value = "Auto", onClick = { clicks++ }) }
        }

        composeTestRule
            .onNodeWithText("Theme")
            .assertIsDisplayed()
            .assert(hasStateDescription("Auto"))
            .assertHasClickAction()
            .performClick()
        composeTestRule.onNodeWithText("Auto").assertDoesNotExist()

        assertEquals(1, clicks)
    }

    @Test
    fun `an info row reads its value as text and offers no tap`() {
        composeTestRule.setContent {
            TitanTheme {
                PreferenceInfoRow(
                    label = "Font scale",
                    value = "System",
                    supporting = "Follows your device",
                )
            }
        }

        composeTestRule.onNodeWithText("Font scale").assertHasNoClickAction()
        composeTestRule.onNodeWithText("System").assertIsDisplayed()
    }

    @Test
    fun `a disabled row announces itself as disabled and ignores the tap`() {
        var clicks = 0
        composeTestRule.setContent {
            TitanTheme {
                PreferenceRow(
                    label = "Restore default templates",
                    supporting = "Every default template is in your list",
                    enabled = false,
                    onClick = { clicks++ },
                )
            }
        }

        composeTestRule
            .onNodeWithText("Restore default templates")
            .assertIsNotEnabled()
            .performClick()
        composeTestRule.onNodeWithText("Every default template is in your list").assertIsDisplayed()

        assertEquals(0, clicks)
    }

    @Test
    fun `a single-line row is still a whole tap target tall`() {
        composeTestRule.setContent {
            TitanTheme { PreferenceRow(label = "Units", value = "Metric", onClick = {}) }
        }

        composeTestRule.onNodeWithText("Units").assertHeightIsAtLeast(MIN_TOUCH_TARGET)
    }
}
