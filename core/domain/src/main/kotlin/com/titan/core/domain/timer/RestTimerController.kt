package com.titan.core.domain.timer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The rest timer between two sets, as a state machine over [RestTimerState]. The countdown is deadline-based, not
 * `delay(1.seconds)` in a loop.
 */
class RestTimerController(
    private val scope: CoroutineScope,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val tick: Duration = DEFAULT_TICK,
) {

    init {
        require(tick > Duration.ZERO) { "the tick interval must be positive, was $tick" }
    }

    private val _state = MutableStateFlow<RestTimerState>(RestTimerState.Idle)

    /** The current state, re-emitted on every transition and on every tick. */
    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    /** Bumped by every command. */
    private val generation = AtomicLong()

    private var countdown: Job? = null
    private var run: Run? = null

    /**
     * Starts (or restarts) a rest of [duration], publishing [RestTimerState.Running] before returning and a fresh
     * `Running` on every whole second after that.
     */
    fun start(duration: Duration) {
        require(duration > Duration.ZERO) { "a rest duration must be positive, was $duration" }
        countDownFrom(remaining = duration, total = duration)
    }

    /** Freezes a running countdown at the time left. A no-op unless the timer is running. */
    fun pause() {
        if (_state.value !is RestTimerState.Running) return
        val paused = run ?: return
        stopCountdown()
        _state.value = RestTimerState.Paused(paused.remainingNow(), paused.total)
    }

    /**
     * Continues a paused countdown from exactly the frozen remainder, keeping the original total. A no-op unless the
     * timer is paused.
     */
    fun resume() {
        val paused = _state.value as? RestTimerState.Paused ?: return
        countDownFrom(remaining = paused.remaining, total = paused.total)
    }

    /**
     * Moves the countdown by [delta] — forward for a positive one, back for a negative — without restarting it.
     *
     * Proof: `timers/adjusted-rest-fits-its-total`.
     */
    fun adjust(delta: Duration) {
        when (val current = _state.value) {
            is RestTimerState.Running -> {
                val live = run ?: return
                moveTo(remaining = live.remainingNow() + delta, total = current.total + delta, running = true)
            }

            is RestTimerState.Paused ->
                moveTo(remaining = current.remaining + delta, total = current.total + delta, running = false)

            RestTimerState.Idle, RestTimerState.Finished -> Unit
        }
    }

    /** Puts the timer at [remaining] out of [total], counting or frozen per [running]. */
    private fun moveTo(
        remaining: Duration,
        total: Duration,
        running: Boolean,
    ) {
        if (!remaining.isFinite() || !total.isFinite()) return
        if (remaining <= Duration.ZERO) {
            stopCountdown()
            _state.value = RestTimerState.Finished
            return
        }
        if (running) {
            countDownFrom(remaining = remaining, total = total)
        } else {
            stopCountdown()
            _state.value = RestTimerState.Paused(remaining, total)
        }
    }

    /** Abandons the countdown and returns to [RestTimerState.Idle]. */
    fun cancel() {
        stopCountdown()
        _state.value = RestTimerState.Idle
    }

    /** Adopts [state] wholesale, taking over a rest that was already in flight. */
    fun restore(state: RestTimerState) {
        when (state) {
            is RestTimerState.Running -> countDownFrom(state.remaining, state.total)

            RestTimerState.Idle, RestTimerState.Finished, is RestTimerState.Paused -> {
                stopCountdown()
                _state.value = state
            }
        }
    }

    /** Replaces whatever is running with a countdown of [remaining], out of [total]. */
    private fun countDownFrom(
        remaining: Duration,
        total: Duration,
    ) {
        stopCountdown()
        val stamp = generation.get()
        if (remaining <= Duration.ZERO) {
            _state.value = RestTimerState.Finished
            return
        }
        val started = Run(mark = timeSource.markNow(), from = remaining, total = total)
        run = started
        _state.value = RestTimerState.Running(remaining, total)
        countdown = scope.launch { countDown(started, stamp) }
    }

    /** Cancels the current countdown, if any, and invalidates anything it has yet to publish. */
    private fun stopCountdown() {
        generation.incrementAndGet()
        countdown?.cancel()
        countdown = null
        run = null
    }

    /**
     * Sleeps to each whole tick of [run] in turn and publishes what is left, then [RestTimerState.Finished] at the
     * deadline.
     */
    private suspend fun countDown(
        run: Run,
        stamp: Long,
    ) {
        var target = tick.coerceAtMost(run.from)
        while (true) {
            delay(target - run.mark.elapsedNow())
            if (generation.get() != stamp) return
            val remaining = run.from - target
            if (remaining <= Duration.ZERO) {
                _state.value = RestTimerState.Finished
                return
            }
            _state.value = RestTimerState.Running(remaining, run.total)
            target = (target + tick).coerceAtMost(run.from)
        }
    }

    /**
     * One countdown's immutable facts: when it started ([mark]), how much it had left at that moment ([from], which is
     * below [total] for a resumed run) and the total it is a remainder of.
     */
    private class Run(
        val mark: TimeMark,
        val from: Duration,
        val total: Duration,
    ) {

        /** What is left right now, floored at zero once the deadline has passed. */
        fun remainingNow(): Duration = (from - mark.elapsedNow()).coerceAtLeast(Duration.ZERO)
    }

    companion object {

        /** How often a running countdown republishes itself. */
        val DEFAULT_TICK: Duration = 1.seconds
    }
}
