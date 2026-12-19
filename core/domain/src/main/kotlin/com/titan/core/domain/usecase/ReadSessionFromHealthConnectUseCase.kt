package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.MeasuredCalories
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.HealthConnectSessionRepository
import kotlinx.coroutines.CancellationException

/**
 * Reads what other apps recorded in Health Connect during one finished session, and keeps it on the session where it
 * improves on what is there: the calories, and the heart rate.
 */
class ReadSessionFromHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val healthConnectSync: HealthConnectSyncScheduler,
) {

    suspend operator fun invoke(sessionId: Long): Result<HealthConnectSessionRead> {
        // Cancellation is rethrown; any other failure is returned.
        return runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                Result.success(read(sessionId))
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    private suspend fun read(sessionId: Long): HealthConnectSessionRead {
        val granted = healthConnect.grantedAccess()
        val session = sessions.getFinished(sessionId)?.session
            ?: return HealthConnectSessionRead(
                calories = CaloriesRead.NOT_FINISHED,
                heartRate = HeartRateRead.NOT_FINISHED,
            )
        val failures = mutableListOf<Throwable>()
        val calories = attempt(failures) { readCalories(session, granted) }
        val heartRate = attempt(failures) { readHeartRate(session, granted) }
        failures.firstOrNull()?.let { first ->
            failures.drop(1).forEach(first::addSuppressed)
            throw first
        }
        return HealthConnectSessionRead(calories = checkNotNull(calories), heartRate = checkNotNull(heartRate))
    }

    /** [read]'s answer, or null with its failure added to [failures]. */
    private inline fun <T : Any> attempt(
        failures: MutableList<Throwable>,
        read: () -> T,
    ): T? =
        runCatching(read).getOrElse { failure ->
            if (failure is CancellationException) throw failure
            failures += failure
            null
        }

    private suspend fun readHeartRate(
        session: WorkoutSession,
        granted: Set<HealthConnectAccess>,
    ): HeartRateRead {
        if (HealthConnectAccess.READ_HEART_RATE !in granted) return HeartRateRead.NOT_PERMITTED

        val endedAt = session.spanEnd()
        val figure = healthConnect.readHeartRate(from = session.createdAt, until = endedAt)?.forSession
        return when {
            figure == null -> HeartRateRead.NOT_FOUND
            figure.average == session.heartRateAvg && figure.max == session.heartRateMax -> HeartRateRead.UNCHANGED
            !sessions.storeHeartRate(session.id, figure) -> HeartRateRead.NOT_FINISHED
            else -> HeartRateRead.STORED
        }
    }

    /** The end of the span a finished [session] is read over: its finish, held after its start. */
    private fun WorkoutSession.spanEnd(): Long {
        val completedAt = checkNotNull(completedAt) { "finished session $id has no completed_at" }
        return completedAt.coerceAtLeast(createdAt + 1)
    }

    private suspend fun readCalories(
        session: WorkoutSession,
        granted: Set<HealthConnectAccess>,
    ): CaloriesRead {
        if (HealthConnectAccess.READ_TOTAL_CALORIES_BURNED !in granted) return CaloriesRead.NOT_PERMITTED
        if (!session.acceptsMeasuredCalories) return CaloriesRead.KEPT

        val endedAt = session.spanEnd()
        val records = healthConnect.readCalories(from = session.createdAt, until = endedAt)
        val figure = MeasuredCalories.of(
            records,
            startedAt = session.createdAt,
            endedAt = endedAt,
            recordedBy = recordedBy(session, granted),
        )

        return when {
            figure == null -> CaloriesRead.NOT_FOUND

            figure == session.calories && session.caloriesSource == CalorieSource.HEALTH_CONNECT ->
                CaloriesRead.UNCHANGED

            !sessions.storeMeasuredCalories(session.id, figure) ->
                if (sessions.getFinished(session.id) == null) CaloriesRead.NOT_FINISHED else CaloriesRead.KEPT

            else -> {
                if (!session.isImported) runCatching { healthConnectSync.requestSync(session.id) }
                CaloriesRead.STORED
            }
        }
    }

    /** The package of the app that recorded an imported [session]. */
    private suspend fun recordedBy(
        session: WorkoutSession,
        granted: Set<HealthConnectAccess>,
    ): String? {
        val id = session.healthConnectId ?: return null
        if (HealthConnectAccess.READ_EXERCISE !in granted) return null
        val records = try {
            healthConnect.readSessions(startedFrom = session.createdAt, startedUntil = session.createdAt + 1)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return null
        }
        return records.firstOrNull { it.id == id }?.origin
    }
}

/** What one run of [ReadSessionFromHealthConnectUseCase] did, one field per kind of data it reads. */
data class HealthConnectSessionRead(
    val calories: CaloriesRead,
    val heartRate: HeartRateRead,
)

/** What [ReadSessionFromHealthConnectUseCase] did with a session's calories. */
enum class CaloriesRead {

    /** Another app's figure is now the session's, in place of what was there. */
    STORED,

    /** Another app's figure is the one already stored. */
    UNCHANGED,

    /** The session holds a figure a measurement does not replace. */
    KEPT,

    /** No other app recorded a figure that fits the session. */
    NOT_FOUND,

    /** [HealthConnectAccess.READ_TOTAL_CALORIES_BURNED] is not granted. */
    NOT_PERMITTED,

    /** The session is still in progress, or gone. */
    NOT_FINISHED,
}

/** What [ReadSessionFromHealthConnectUseCase] did with a session's heart rate. */
enum class HeartRateRead {

    /** The figures recorded over the session are now its own, in place of any read before. */
    STORED,

    /** The figures recorded over the session are the ones already stored. */
    UNCHANGED,

    /** Nothing was recorded over the session, or nothing that can be a heart rate. */
    NOT_FOUND,

    /** [HealthConnectAccess.READ_HEART_RATE] is not granted. */
    NOT_PERMITTED,

    /** The session is still in progress, or gone. */
    NOT_FINISHED,
}
