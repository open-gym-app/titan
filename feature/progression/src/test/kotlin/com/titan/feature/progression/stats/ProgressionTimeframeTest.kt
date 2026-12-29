package com.titan.feature.progression.stats

import androidx.lifecycle.SavedStateHandle
import com.titan.feature.progression.afterProcessDeath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The shared selection's own rules, tested without a screen around them. */
class ProgressionTimeframeTest {

    @Test
    fun `a handle holding a selection puts it back`() =
        runTest {
            val handle = savedStateHolding(StatsTimeframe.YEAR)

            val restored = ProgressionTimeframe()
            restored.restoreThrough(handle, mirror())

            assertEquals(StatsTimeframe.YEAR, restored.selected.value)
        }

    @Test
    fun `a screen rebuilt after a later choice does not walk it back`() =
        runTest {
            val hub = savedStateHolding(StatsTimeframe.YEAR)
            val drillDown = savedStateHolding(StatsTimeframe.YEAR)

            val timeframe = ProgressionTimeframe()
            timeframe.restoreThrough(drillDown, mirror())
            timeframe.select(StatsTimeframe.QUARTER)

            timeframe.restoreThrough(hub, mirror())

            assertEquals(StatsTimeframe.QUARTER, timeframe.selected.value)
        }

    /** A handle as a screen that had [timeframe] selected leaves it behind. */
    private fun TestScope.savedStateHolding(timeframe: StatsTimeframe): SavedStateHandle {
        val handle = SavedStateHandle()
        ProgressionTimeframe().apply {
            restoreThrough(handle, mirror())
            select(timeframe)
        }
        return handle.afterProcessDeath()
    }

    /** A scope for the mirror, unconfined. */
    private fun TestScope.mirror() = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
}
