package com.titan.core.ui.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.titan.core.ui.theme.LocalReducedMotion
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The level sweep, driven by a held clock. */
@RunWith(RobolectricTestRunner::class)
class LevelSweepTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `a run of levels is played one crossing at a time, in order`() {
        val sweep = sweepFrom(fromLevel = 3, toLevel = 5)

        assertEquals(3, sweep().level)
        assertEquals(0, sweep().crossings)

        composeTestRule.mainClock.advanceTimeBy(ONE_CROSSING)
        assertEquals(4, sweep().level)
        assertEquals(1, sweep().crossings)

        composeTestRule.mainClock.advanceTimeBy(ONE_CROSSING)
        assertEquals(5, sweep().level)
        assertEquals(2, sweep().crossings)
    }

    @Test
    fun `the number changes only after the bar has arrived`() {
        val sweep = sweepFrom(fromLevel = 3, toLevel = 4)

        composeTestRule.mainClock.advanceTimeBy(MID_SWEEP)
        assertEquals(3, sweep().level)
        assertEquals(0, sweep().crossings)
        assertEquals(true, sweep().fraction.value > 0f)
    }

    @Test
    fun `the sweep settles on where the user actually stands`() {
        val sweep = sweepFrom(fromLevel = 3, toLevel = 4, toFraction = 0.12f)

        composeTestRule.mainClock.advanceTimeBy(WHOLE_SEQUENCE)

        assertEquals(4, sweep().level)
        assertEquals(0.12f, sweep().fraction.value, TOLERANCE)
    }

    @Test
    fun `a session that crossed nothing announces nothing`() {
        val sweep = sweepFrom(fromLevel = 4, toLevel = 4, toFraction = 0.6f)

        composeTestRule.mainClock.advanceTimeBy(WHOLE_SEQUENCE)

        assertEquals(4, sweep().level)
        assertEquals(0, sweep().crossings)
        assertEquals(0.6f, sweep().fraction.value, TOLERANCE)
    }

    @Test
    fun `reduced motion lands on the outcome with no ceremony to sit through`() {
        val sweep = sweepFrom(fromLevel = 3, toLevel = 5, toFraction = 0.12f, reducedMotion = true)

        assertEquals(5, sweep().level)
        assertEquals(0, sweep().crossings)
        assertEquals(0.12f, sweep().fraction.value, TOLERANCE)
    }

    /** Composes a sweep and hands back a reader for it. */
    private fun sweepFrom(
        fromLevel: Int,
        toLevel: Int,
        fromFraction: Float = 0.2f,
        toFraction: Float = 0.3f,
        reducedMotion: Boolean = false,
    ): () -> LevelSweep {
        composeTestRule.mainClock.autoAdvance = false

        lateinit var latest: LevelSweep
        composeTestRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                latest = rememberLevelSweep(
                    fromLevel = fromLevel,
                    fromFraction = fromFraction,
                    toLevel = toLevel,
                    toFraction = toFraction,
                )
            }
        }
        return { latest }
    }

    private companion object {

        /** Comfortably past one sweep and its hold. */
        const val ONE_CROSSING = 1_200L

        /** Into a sweep but nowhere near its end. */
        const val MID_SWEEP = 200L

        /** Past every crossing and the final settle. */
        const val WHOLE_SEQUENCE = 5_000L

        const val TOLERANCE = 0.001f
    }
}
