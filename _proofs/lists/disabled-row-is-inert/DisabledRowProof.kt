// proof:target core/ui
package com.titan.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** `lists/disabled-row-is-inert`, with the same row enabled to show that both ways to delete are looked at. */
@RunWith(RobolectricTestRunner::class)
class DisabledRowProof {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var enabled by mutableStateOf(false)
    private var deletes = 0

    @Test
    fun `only an enabled row can be deleted`() {
        composeTestRule.setContent {
            TitanTheme {
                SwipeToDelete({ deletes++ }, "Delete", Modifier.testTag("row").fillMaxWidth(), enabled = enabled) {
                    Text(text = "80 kg", modifier = Modifier.fillMaxWidth())
                }
            }
        }

        assertEquals(0, deleteEveryWay())
        enabled = true
        assertEquals(2, deleteEveryWay())
        assertEquals(2, disableWhileDragged())
    }

    private fun disableWhileDragged(): Int {
        val row = composeTestRule.onNodeWithTag("row")
        row.performTouchInput {
            down(centerRight)
            moveTo(centerLeft)
        }
        enabled = false
        composeTestRule.waitForIdle()
        row.performTouchInput { up() }
        composeTestRule.waitForIdle()
        return deletes
    }

    private fun deleteEveryWay(): Int {
        composeTestRule.waitForIdle()
        val row = composeTestRule.onNodeWithTag("row")
        row.performTouchInput {
            down(centerRight)
            moveTo(centerLeft)
            up()
        }
        val actions = row.fetchSemanticsNode().config.getOrElse(SemanticsActions.CustomActions) { emptyList() }
        composeTestRule.runOnUiThread { actions.forEach { it.action() } }
        composeTestRule.waitForIdle()
        return deletes
    }
}
