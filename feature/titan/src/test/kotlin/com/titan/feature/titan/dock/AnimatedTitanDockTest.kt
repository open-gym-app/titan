package com.titan.feature.titan.dock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanVitals
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AnimatedTitanDockTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var state: TitanDockUiState by mutableStateOf(TitanDockUiState.Hidden)

    private fun show(reducedMotion: Boolean) {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            TitanTheme(reducedMotion = reducedMotion) {
                AnimatedTitanDock(state, onOpen = {}, modifier = Modifier.testTag(DOCK))
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
    }

    /** The view model's next state; sent on at once, since the paused clock never applies it. */
    private fun emit(next: TitanDockUiState) {
        state = next
        Snapshot.sendApplyNotifications()
    }

    private fun height(): Dp = composeTestRule.onNodeWithTag(DOCK).getBoundsInRoot().let { it.bottom - it.top }

    @Test
    fun `a titan read after the tabs grows the dock in rather than popping it in`() {
        show(reducedMotion = false)
        composeTestRule.onNodeWithContentDescription(SPOKEN).assertDoesNotExist()

        emit(BRICK)
        composeTestRule.mainClock.advanceTimeBy(FRAMES_INTO_THE_ANIMATION)
        val growing = height()
        composeTestRule.mainClock.advanceTimeBy(PAST_THE_ANIMATION)
        val settled = height()

        assertTrue("the dock should be part-grown, was $growing of $settled", growing > Dp(0f) && growing < settled)
        composeTestRule.onNodeWithContentDescription(SPOKEN).assertExists()
    }

    @Test
    fun `with reduced motion the dock appears at full height at once, and goes at once`() {
        show(reducedMotion = true)

        emit(BRICK)
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.advanceTimeByFrame()
        val first = height()
        composeTestRule.mainClock.advanceTimeBy(PAST_THE_ANIMATION)
        assertEquals(height(), first)

        emit(TitanDockUiState.Hidden)
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithContentDescription(SPOKEN).assertDoesNotExist()
    }

    @Test
    fun `a titan lost while shown keeps drawing until the dock has sunk away`() {
        emit(BRICK)
        show(reducedMotion = false)
        composeTestRule.mainClock.advanceTimeBy(PAST_THE_ANIMATION)

        emit(TitanDockUiState.Hidden)
        composeTestRule.mainClock.advanceTimeBy(FRAMES_INTO_THE_ANIMATION)
        composeTestRule.onNodeWithContentDescription(SPOKEN).assertExists()

        composeTestRule.mainClock.advanceTimeBy(PAST_THE_ANIMATION)
        composeTestRule.onNodeWithContentDescription(SPOKEN).assertDoesNotExist()
    }

    private companion object {
        const val DOCK = "dock"
        const val SPOKEN = "Brick: Hanging out. Open titan."

        /** A few frames in: past the first, well short of the default spring settling. */
        const val FRAMES_INTO_THE_ANIMATION = 64L
        const val PAST_THE_ANIMATION = 2_000L

        val BRICK = TitanDockUiState.Shown(
            speciesId = "iron_cub",
            name = "Brick",
            level = 14,
            activity = TitanActivity.IDLE,
            place = null,
            vitals = TitanVitals(fuel = 80, energy = 80, spirit = 60),
            alert = null,
            head = null,
            face = null,
        )
    }
}
