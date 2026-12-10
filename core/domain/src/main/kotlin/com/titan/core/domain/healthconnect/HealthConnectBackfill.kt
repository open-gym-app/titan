package com.titan.core.domain.healthconnect

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * Runs the sharing of past workouts and weigh-ins with Health Connect somewhere that outlives the
 * screen that started it — see [com.titan.core.domain.usecase.BackfillHealthConnectUseCase] for
 * what is shared.
 *
 * ### Only ever started by the user
 *
 * Nothing calls [start] but the Health Connect screen's own button. Granting access does not: a
 * user who connects to share what they log from now on has not said their whole history should go
 * too, and a run they did not ask for would spend the app's Health Connect quota — which the
 * workout they finish next needs — on hundreds of writes at a moment they did not choose.
 *
 * ### Why a port
 *
 * A history takes minutes to write, a call at a time, and a ViewModel's scope ends when the user
 * leaves the screen. `:core:data` runs it as one unique WorkManager job, which survives that,
 * resumes after the process is killed, and waits out Health Connect's rate limit rather than
 * failing on it.
 */
interface HealthConnectBackfillRunner {

    /**
     * What the run is doing, or how the last one ended. Emits the current value on subscription
     * and every change after it; never completes and never fails.
     */
    fun observe(): Flow<HealthConnectBackfillRun>

    /** Starts sharing what [request] covers. Does nothing while a run is already going. */
    suspend fun start(request: HealthConnectBackfillRequest)

    /**
     * Stops the run, if there is one. What it has written stays written; a run started again
     * rewrites it in place rather than adding to it, since every record is keyed by its row.
     */
    suspend fun cancel()
}

/**
 * How far back sharing past workouts goes. The screen offers these three, each with how many
 * workouts and weigh-ins it covers, so the user can see what they are about to send before they
 * send it.
 *
 * Serializable, and so persisted by name, because the screen keeps the choice in its saved state
 * while the dialog is open.
 */
@Serializable
enum class HealthConnectBackfillRange {

    /** The last 30 days: what most users connecting for the first time are missing. */
    LAST_30_DAYS,

    /** The last 365 days. */
    LAST_YEAR,

    /** The whole history. */
    EVERYTHING,
    ;

    /**
     * The earliest start a session, or measurement time an entry, may have to be shared, for a
     * run asked for at [nowMillis]. Zero for [EVERYTHING]: nothing in the app is dated before the
     * epoch.
     */
    fun startedFrom(nowMillis: Long): Long =
        when (this) {
            LAST_30_DAYS -> (nowMillis - MONTH_DAYS * DAY_MILLIS).coerceAtLeast(0L)
            LAST_YEAR -> (nowMillis - YEAR_DAYS * DAY_MILLIS).coerceAtLeast(0L)
            EVERYTHING -> 0L
        }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
        const val MONTH_DAYS = 30L
        const val YEAR_DAYS = 365L
    }
}

/**
 * What one run of sharing past data covers.
 *
 * @property startedFrom epoch milliseconds: sessions that started, and entries measured, from here
 *   on — see [HealthConnectBackfillRange.startedFrom]. Fixed when the run is asked for, so a run
 *   that resumes tomorrow covers what the user was shown today.
 * @property includeFileImports whether sessions imported from another app's file go too. The user
 *   is asked, and told why: the app they came from may have written them to Health Connect
 *   already.
 */
data class HealthConnectBackfillRequest(
    val startedFrom: Long,
    val includeFileImports: Boolean,
)

/**
 * How much there is to share from one starting point, as the screen shows it before anything is
 * sent.
 *
 * @property workouts the finished sessions logged in Titan.
 * @property workoutsFromFiles the finished sessions imported from another app's file.
 * @property measurements the body measurements with a weight or a body fat.
 * @property measurementsWithWeight those of [measurements] holding a weight; all of them unless
 *   said otherwise.
 * @property measurementsWithBodyFat those of [measurements] holding a body fat; all of them
 *   unless said otherwise.
 */
data class HealthConnectBackfillCount(
    val workouts: Int,
    val workoutsFromFiles: Int,
    val measurements: Int,
    val measurementsWithWeight: Int = measurements,
    val measurementsWithBodyFat: Int = measurements,
) {

    /**
     * How many of [measurements] a run sends when only [writable] may be written: each figure has
     * its own permission, so an entry holding only a figure that is not granted is left out —
     * counting it would promise a weigh-in the run cannot send.
     */
    fun measurementsWritable(writable: Collection<HealthConnectBodyMetric>): Int {
        val weight = HealthConnectBodyMetric.WEIGHT in writable
        val bodyFat = HealthConnectBodyMetric.BODY_FAT in writable
        return when {
            weight && bodyFat -> measurements
            weight -> measurementsWithWeight
            bodyFat -> measurementsWithBodyFat
            else -> 0
        }
    }
}

/** The two passes of a run, in order, and the end. Persisted by name with a run's position. */
enum class HealthConnectBackfillPhase {

    /** Writing the sessions, newest first. */
    WORKOUTS,

    /** Writing the weigh-ins and body fat readings, newest first. */
    MEASUREMENTS,

    /** Nothing left. */
    DONE,
}

/**
 * Where a run is: which pass, the last row it wrote in that pass, and how many it has dealt with.
 *
 * Small and flat on purpose: `:core:data` stores it after every batch, so a run killed part way
 * resumes after the last batch it finished rather than from the newest workout again. Resuming
 * from an older position is harmless — every record is keyed by its row, so a second write of one
 * replaces the first — and only costs the calls.
 *
 * @property beforeAt the start (for a session) or measurement time (for an entry) of the last row
 *   written in [phase], or `Long.MAX_VALUE` before the first.
 * @property beforeId that row's id, or `Long.MAX_VALUE` before the first.
 * @property done how many rows the run has dealt with, across both passes.
 * @property total how many there were to deal with when the run began — what [done] is shown
 *   against. Rows logged or deleted since can leave the two apart, so a screen clamps one to the
 *   other.
 * @property shared how many of [done] were written: not a row deleted since the run began, nor
 *   one Health Connect refused as a record — what the finished run says it shared.
 */
data class HealthConnectBackfillPosition(
    val phase: HealthConnectBackfillPhase,
    val beforeAt: Long = Long.MAX_VALUE,
    val beforeId: Long = Long.MAX_VALUE,
    val done: Int = 0,
    val total: Int = 0,
    val shared: Int = 0,
)

/** What one batch of a run ended in. */
sealed interface HealthConnectBackfillStep {

    /** Where the run is now. */
    val position: HealthConnectBackfillPosition

    /** A batch written; there is more. */
    data class Advanced(override val position: HealthConnectBackfillPosition) : HealthConnectBackfillStep

    /** Everything written. */
    data class Finished(override val position: HealthConnectBackfillPosition) : HealthConnectBackfillStep

    /**
     * A write, or the read of the next page, failed with [failure]; [position] is just after the
     * last session written, or before the batch of entries whose write failed, so the run can pick
     * up there. A [HealthConnectError] or a `SecurityException` says access was taken back or
     * Health Connect is not there, and the rest are the provider's own failures, a rate limit
     * among them; the runner tells apart which of them end the run. A row Health Connect refuses
     * as a record is not one of these: it is skipped (see
     * [com.titan.core.domain.usecase.BackfillHealthConnectUseCase]).
     */
    data class Stopped(
        override val position: HealthConnectBackfillPosition,
        val failure: Throwable,
    ) : HealthConnectBackfillStep
}

/** Where sharing past data is, as [HealthConnectBackfillRunner.observe] reports it. */
sealed interface HealthConnectBackfillRun {

    /** No run going, and none recently ended. */
    data object None : HealthConnectBackfillRun

    /**
     * A run is going.
     *
     * @property done how many rows it has dealt with.
     * @property total how many it began with; zero before it has counted them.
     * @property waiting whether it is waiting out a failure from Health Connect — its rate limit
     *   reached, or a call that failed and will be tried again. A run between attempts for any
     *   other reason, such as the system's time limit on background work, is not.
     */
    data class Running(
        val done: Int,
        val total: Int,
        val waiting: Boolean,
    ) : HealthConnectBackfillRun

    /** The run finished, having written [shared] rows. */
    data class Completed(val shared: Int) : HealthConnectBackfillRun

    /**
     * The run stopped before the end and will not resume on its own: access was taken back, or the
     * provider kept failing. What it wrote stays; a new run finishes the job.
     */
    data object Failed : HealthConnectBackfillRun

    /** The user stopped the run. What it wrote stays; a new run finishes the job. */
    data object Cancelled : HealthConnectBackfillRun
}
