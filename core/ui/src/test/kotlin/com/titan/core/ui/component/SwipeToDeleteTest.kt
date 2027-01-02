package com.titan.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.LayoutDirection
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The drag that deletes a row, and the gestures that don't. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class SwipeToDeleteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var rowEnabled by mutableStateOf(true)
    private var deletes = 0

    @Test
    fun `a drag across the whole row deletes it`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerRight)
            moveTo(centerLeft)
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, deletes)
    }

    @Test
    fun `a drag let go half way across deletes it`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerRight)
            moveTo(center)
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, deletes)
    }

    @Test
    fun `negative - a drag let go a quarter of the way deletes nothing`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerRight)
            moveTo(centerRight - Offset((right - left) / 4f, 0f))
            up()
        }

        assertEquals(0, deletes)
    }

    @Test
    fun `negative - a flick is not a drag across the row`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            swipeLeft(startX = right, endX = right - (right - left) / 3f, durationMillis = 50)
        }

        assertEquals(0, deletes)
    }

    @Test
    fun `negative - a drag the other way deletes nothing`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerLeft)
            moveTo(centerRight)
            up()
        }

        assertEquals(0, deletes)
    }

    @Test
    fun `negative - a row that cannot be written to does not move`() {
        swipeToDelete(enabled = false)

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerRight)
            moveTo(centerLeft)
            up()
        }

        assertEquals(0, deletes)
    }

    @Test
    fun `negative - a row disabled while it is dragged is not deleted`() {
        swipeToDelete()
        val row = composeTestRule.onNodeWithTag(ROW)

        row.performTouchInput {
            down(centerRight)
            moveTo(centerLeft)
        }
        rowEnabled = false
        composeTestRule.waitForIdle()

        assertEquals(0f, contentLeft(), 0.5f)

        row.performTouchInput { up() }
        composeTestRule.waitForIdle()

        assertEquals(0, deletes)
    }

    @Test
    fun `negative - a drag across the row that is cancelled deletes nothing`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerRight)
            moveTo(centerLeft)
            cancel()
        }
        composeTestRule.waitForIdle()

        assertEquals(0, deletes)
        assertEquals(0f, contentLeft(), 0.5f)
    }

    @Test
    fun `a drag taken over by a second finger deletes the row once both are lifted`() {
        swipeToDelete()

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(0, centerRight)
            moveTo(0, centerLeft)
            down(1, center)
            up(0)
            up(1)
        }
        composeTestRule.waitForIdle()

        assertEquals(1, deletes)
    }

    @Test
    fun `the same thing is offered as an action, because TalkBack cannot swipe`() {
        swipeToDelete()

        val action = composeTestRule.onNodeWithTag(ROW)
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
            .single()

        assertEquals("Delete set 3", action.label)
        action.action()
        composeTestRule.waitForIdle()

        assertEquals(1, deletes)
    }

    @Test
    fun `negative - a row that cannot be written to offers no delete action`() {
        swipeToDelete(enabled = false)

        val config = composeTestRule.onNodeWithTag(ROW).fetchSemanticsNode().config

        assertTrue(config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.isEmpty())
    }

    @Test
    fun `the row follows the finger in a right-to-left layout`() {
        swipeToDelete(layoutDirection = LayoutDirection.Rtl)

        composeTestRule.onNodeWithTag(ROW).performTouchInput {
            down(centerRight)
            moveTo(center)
        }

        assertTrue(contentLeft() < 0f)
    }

    @Test
    fun `a row caught on its way back stays under the finger`() {
        swipeToDelete()
        val row = composeTestRule.onNodeWithTag(ROW)
        composeTestRule.mainClock.autoAdvance = false

        row.performTouchInput {
            down(centerRight)
            moveTo(centerRight - Offset(width * 0.3f, 0f))
            up()
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        row.performTouchInput {
            down(center)
            moveTo(center - Offset(width * 0.2f, 0f))
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        val held = contentLeft()
        composeTestRule.mainClock.advanceTimeBy(SETTLED_MS)

        assertTrue(held < 0f)
        assertEquals(held, contentLeft(), 0.5f)

        row.performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(SETTLED_MS)

        assertEquals(0f, contentLeft(), 0.5f)
    }

    private fun contentLeft(): Float = composeTestRule.onNodeWithText(CONTENT).fetchSemanticsNode().positionInRoot.x

    private fun swipeToDelete(
        enabled: Boolean = true,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        rowEnabled = enabled
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                TitanTheme {
                    SwipeToDelete(
                        onDelete = { deletes++ },
                        actionLabel = "Delete set 3",
                        modifier = Modifier.testTag(ROW).fillMaxWidth(),
                        enabled = rowEnabled,
                    ) {
                        Text(text = CONTENT, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    private companion object {
        const val ROW = "row"
        const val CONTENT = "80 kg × 5"

        /** Longer than the row takes to spring back. */
        const val SETTLED_MS = 2_000L
    }
}
