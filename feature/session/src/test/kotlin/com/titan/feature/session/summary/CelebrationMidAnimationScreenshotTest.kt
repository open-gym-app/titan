package com.titan.feature.session.summary

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.titan.core.ui.theme.TitanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The celebration mid-animation, as a reference image. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CelebrationMidAnimationScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `the confetti fall through the banner rather than piling on its top edge`() {
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            TitanTheme(reducedMotion = false) {
                SessionSummaryScreen(
                    state = previewState(celebration = previewMilestoneCelebration()),
                    onEvent = {},
                    onExit = {},
                )
            }
        }

        composeTestRule.mainClock.advanceTimeBy(MID_RAIN_MILLIS)
        composeTestRule.onRoot().captureRoboImage(RAIN_REFERENCE)
    }

    @Test
    fun `a milestone detonates outward instead of raining down`() {
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            TitanTheme(reducedMotion = false) {
                SessionSummaryScreen(
                    state = previewState(celebration = previewMilestoneCelebration()),
                    onEvent = {},
                    onExit = {},
                )
            }
        }

        composeTestRule.mainClock.advanceTimeBy(MID_DETONATION_MILLIS)
        composeTestRule.onRoot().captureRoboImage(BURST_REFERENCE)
    }

    private companion object {
        const val RAIN_REFERENCE = "celebration_mid_rain.png"
        const val BURST_REFERENCE = "celebration_mid_detonation.png"

        /** Well into the burst the first crossing throws. */
        const val MID_RAIN_MILLIS = 1_600L

        /** Into the burst thrown by the second crossing. */
        const val MID_DETONATION_MILLIS = 2_000L
    }
}
