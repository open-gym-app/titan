package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSegment
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.healthconnect.SetFigures
import com.titan.core.domain.healthconnect.SetSegments
import com.titan.core.domain.healthconnect.removeSetFiguresExcept
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.SessionEffortValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Writes one finished session to Health Connect as an `ExerciseSessionRecord`, with its calories beside it as a
 * `TotalCaloriesBurnedRecord` and its cardio sets' distance, elevation and steps as a `DistanceRecord`, an
 * `ElevationGainedRecord` and a `StepsRecord` each.
 */
class SyncToHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val versions: HealthConnectVersions,
    private val setsConsent: HealthConnectSetsConsent,
    private val clock: Clock = Clock.SYSTEM,
    private val removals: HealthConnectSyncScheduler? = null,
) {

    suspend operator fun invoke(sessionId: Long): Result<HealthConnectSyncOutcome> {
        // Cancellation is rethrown; any other failure is returned.
        return runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                write(sessionId)
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    private suspend fun write(sessionId: Long): Result<HealthConnectSyncOutcome> {
        val granted = healthConnect.grantedAccess()
        if (HealthConnectAccess.WRITE_EXERCISE !in granted) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE))
        }
        return Result.success(writeGranted(sessionId, granted, includeFromFile = false))
    }

    /** Writes session [sessionId]'s records under [granted], which holds [HealthConnectAccess.WRITE_EXERCISE]. */
    internal suspend fun writeGranted(
        sessionId: Long,
        granted: Set<HealthConnectAccess>,
        includeFromFile: Boolean,
    ): HealthConnectSyncOutcome {
        val read = sessions.getFinished(sessionId) ?: return HealthConnectSyncOutcome.NOT_FINISHED
        notWritten(read.session, includeFromFile)?.let { return it }
        val version = versions.next(atLeast = clock.nowMillis().coerceAtLeast(read.session.updatedAt))
        val finished = sessions.getFinished(sessionId) ?: return HealthConnectSyncOutcome.NOT_FINISHED
        return notWritten(finished.session, includeFromFile) ?: writeFinished(finished, version, granted)
    }

    /**
     * Writes [finished]'s records under [version] and [granted], and removes them again if the session was deleted
     * while they were being written.
     */
    private suspend fun writeFinished(
        finished: FinishedSessionActivity,
        version: Long,
        granted: Set<HealthConnectAccess>,
    ): HealthConnectSyncOutcome {
        val session = finished.session
        val sessionId = session.id
        val completedAt = checkNotNull(session.completedAt) { "finished session ${session.id} has no completed_at" }
        val endedAt = HealthConnectSession.endOf(startedAt = session.createdAt, finishedAt = completedAt)

        val writes = runCatching { writeRecords(finished, endedAt, version, granted) }
        val gone = withContext(NonCancellable) { sessions.getFinished(sessionId) == null }
        writes.exceptionOrNull()?.let { failure ->
            if (failure !is CancellationException) return@let
            if (gone) {
                runCatching {
                    removals?.requestDelete(
                        sessionId = session.id,
                        startedAt = session.createdAt,
                        finishedAt = completedAt,
                    )
                }
            }
            throw failure
        }
        if (gone) {
            removeRecords(session, endedAt, granted)
            return HealthConnectSyncOutcome.NOT_FINISHED
        }
        writes.getOrThrow()
        return HealthConnectSyncOutcome.WRITTEN
    }

    /**
     * Removes the records this run wrote for [session], deleted while they were being written: its sets' figures and
     * calories over `[session.createdAt, endedAt)`, each where its permission is [granted], then the session.
     */
    private suspend fun removeRecords(
        session: WorkoutSession,
        endedAt: Long,
        granted: Set<HealthConnectAccess>,
    ) {
        val failure = runCatching {
            healthConnect.removeSessionFigures(session.id, session.createdAt, endedAt, granted)
            healthConnect.deleteSession(sessionId = session.id, startedAt = session.createdAt)
        }.exceptionOrNull() ?: return
        val queue = removals ?: throw failure
        queue.requestDelete(
            sessionId = session.id,
            startedAt = session.createdAt,
            finishedAt = checkNotNull(session.completedAt),
        )
        if (failure is CancellationException) throw failure
    }

    /**
     * Why [session] is not written — Health Connect's own, or a file import the user did not ask to share — or null
     * when it is.
     */
    private fun notWritten(
        session: WorkoutSession,
        includeFromFile: Boolean,
    ): HealthConnectSyncOutcome? =
        when {
            session.isImported -> HealthConnectSyncOutcome.IMPORTED
            session.importedFromFile && !includeFromFile -> HealthConnectSyncOutcome.FROM_FILE
            else -> null
        }

    /**
     * Writes [finished]'s session record over `[createdAt, endedAt)` under [version], then its calories and its sets'
     * figures, each where its permission is [granted].
     */
    private suspend fun writeRecords(
        finished: FinishedSessionActivity,
        endedAt: Long,
        version: Long,
        granted: Set<HealthConnectAccess>,
    ) {
        val session = finished.session
        val record = HealthConnectSession(
            startedAt = session.createdAt,
            endedAt = endedAt,
            activity = finished.activity,
            title = session.name,
            notes = session.notes,
            segments = segmentsOf(session, endedAt),
        )
        try {
            healthConnect.writeSession(sessionId = session.id, version = version, session = record)
        } catch (refused: IllegalArgumentException) {
            if (record.segments.isEmpty()) throw refused
            healthConnect.writeSession(
                sessionId = session.id,
                version = version,
                session = record.copy(segments = emptyList()),
            )
        }

        if (HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED in granted) {
            val kilocalories = session.calories
                ?.takeIf { it in CALORIES && session.caloriesSource != CalorieSource.HEALTH_CONNECT }
            if (kilocalories == null) {
                healthConnect.deleteCalories(sessionId = session.id, startedAt = session.createdAt)
            } else {
                healthConnect.writeCalories(
                    sessionId = session.id,
                    version = version,
                    calories = HealthConnectCalories(
                        startedAt = session.createdAt,
                        endedAt = endedAt,
                        kilocalories = kilocalories,
                        source = session.caloriesSource,
                    ),
                )
            }
        }

        writeSetFigures(session.id, session.createdAt, endedAt, version, granted)
    }

    private suspend fun segmentsOf(
        session: WorkoutSession,
        endedAt: Long,
    ): List<HealthConnectSegment> {
        val supported = runCatching { healthConnect.supportsSets() }.getOrDefault(false)
        if (!supported || !setsConsent.isGiven()) return emptyList()
        return SetSegments.of(sessions.getPerformedSets(session.id), session.createdAt, endedAt)
    }

    /**
     * Writes the figures of session [sessionId]'s cardio sets that [granted] allows, then removes every earlier record
     * of those figures this write did not make.
     */
    private suspend fun writeSetFigures(
        sessionId: Long,
        startedAt: Long,
        endedAt: Long,
        version: Long,
        granted: Set<HealthConnectAccess>,
    ) {
        val metrics = HealthConnectSetMetric.entries.filterTo(mutableSetOf()) { it.writeAccess in granted }
        if (metrics.isEmpty()) return
        val figures = SetFigures.of(sessions.getCardioSets(sessionId), startedAt, endedAt, metrics)
        if (figures.isNotEmpty()) healthConnect.writeSetFigures(sessionId, startedAt, version, figures)
        metrics.forEach { metric ->
            healthConnect.removeSetFiguresExcept(
                metric = metric,
                sessionId = sessionId,
                sessionStartedAt = startedAt,
                sessionEndedAt = endedAt,
                keep = figures.filter { it.metric == metric }.mapTo(mutableSetOf()) { it.setId },
            )
        }
    }

    private companion object {
        val CALORIES = SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX
    }
}

/** What [SyncToHealthConnectUseCase] did with a session it was allowed to look at. */
enum class HealthConnectSyncOutcome {

    /** Written, or rewritten over an earlier write of the same session. */
    WRITTEN,

    /** Still in progress, or gone. */
    NOT_FINISHED,

    /** Came from Health Connect in the first place. */
    IMPORTED,

    /** Came from another app's file, which may have written it to Health Connect already. */
    FROM_FILE,
}
