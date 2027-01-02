package com.titan.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class DeletionFailedDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `it says data may remain, and its button dismisses it`() {
        var dismissals = 0
        composeTestRule.setContent { TitanTheme { DeletionFailedDialog(onDismiss = { dismissals++ }) } }

        composeTestRule.onNodeWithText("Some data may remain", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("OK").performClick()

        assertEquals(1, dismissals)
    }
}
