@file:OptIn(ExperimentalCoroutinesApi::class)

package com.titan.core.domain.timer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** A controller whose countdown and clock both run on the test scheduler. */
fun TestScope.restTimer(tick: Duration = RestTimerController.DEFAULT_TICK) =
    RestTimerController(
        scope = backgroundScope,
        timeSource = testScheduler.timeSource,
        tick = tick,
    )

/** Everything a controller has published, with the virtual instant of each publication. */
class RestTimerRecording {

    private val published = mutableListOf<Pair<RestTimerState, Long>>()

    /** Every state published so far, oldest first. */
    val states: List<RestTimerState> get() = published.map { it.first }

    /** The instants, in virtual milliseconds, at which states matching [predicate] were published. */
    fun instantsOf(predicate: (RestTimerState) -> Boolean): List<Long> =
        published.filter { predicate(it.first) }.map { it.second }

    /** The instant [state] was first published, in virtual milliseconds. */
    fun instantOf(state: RestTimerState): Long =
        instantsOf { it == state }.firstOrNull()
            ?: throw AssertionError("$state was never published; saw $states")

    internal fun add(
        state: RestTimerState,
        atMillis: Long,
    ) {
        published += state to atMillis
    }
}

/** Starts recording what [controller] publishes and returns the live [RestTimerRecording]. */
fun TestScope.record(controller: RestTimerController): RestTimerRecording {
    val recording = RestTimerRecording()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        controller.state.collect { recording.add(it, testScheduler.currentTime) }
    }
    return recording
}

/** Runs virtual time out well past any deadline these tests set up. */
fun TestScope.runOutTheClock() {
    testScheduler.advanceTimeBy(1.hours)
}

/** Advances virtual time. */
fun TestScope.advanceTimeTo(offset: Duration) {
    val remaining = offset.inWholeMilliseconds - testScheduler.currentTime
    require(remaining >= 0) { "cannot rewind virtual time to $offset" }
    testScheduler.advanceTimeBy(remaining)
    testScheduler.runCurrent()
}
