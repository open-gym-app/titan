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
 * Reads what other apps recorded in Health Connect during one finished session, and keeps it on
 * the session where it improves on what is there. Today that is the calories.
 *
 * ### When the recap comes on screen
 *
 * The recap runs this every time it comes on screen — opened, on a workout just finished or on one
 * from the history, or returned to from another app — and not only at the finish. Health Connect
 * allows a read only while the app is in the foreground — Titan holds no background read
 * permission — and a watch often syncs its workout minutes or hours after it ended, so a read at
 * the finish alone would mostly find nothing. The screen the user comes back to is the place to
 * look again.
 *
 * ### One session, several reads
 *
 * The session is looked up once and each kind of data is read under its own permission, as
 * [HealthConnectAccess] gives each its own switch: one the user refused leaves the others to run,
 * and comes back in [HealthConnectSessionRead] as [CaloriesRead.NOT_PERMITTED] rather than as a
 * failure of the whole read. Another kind of data read on the recap is another field
 * there and another step here.
 *
 * ### The calories
 *
 * The figure other apps recorded over the session's span ([MeasuredCalories], which leaves Titan's
 * own record out and takes one app's figure rather than a sum) takes the place of an estimate, of
 * an earlier figure from Health Connect, and of no figure at all — never of one the user typed or
 * cleared, one from an imported file, or one of unknown origin
 * ([WorkoutSession.acceptsMeasuredCalories]). A session whose figure stays is not read for at all.
 * For a session imported from Health Connect, the app that recorded it gives its figure first, as
 * on the import, so a later visit does not swap it for another app's.
 *
 * A figure stored here goes to Health Connect's side too: [healthConnectSync] is asked to write the
 * session's records again, which removes the estimate's calories record the finish wrote —
 * [SyncToHealthConnectUseCase] does not write a figure that came from Health Connect, which is
 * there already under the app that measured it. Asked only for a session logged here; an imported
 * one never had a record of Titan's. Best-effort: the figure is saved, and a queue that refused
 * leaves the estimate's record until the session's next sync.
 *
 * No figure, a refused permission, or no Health Connect at all leave the calories as they are.
 *
 * ### Refusals
 *
 * [HealthConnectError.Unavailable] comes back in the [Result], as from every Health Connect use
 * case, and anything the provider or the database throws comes back there too, except a
 * cancellation. The recap drops all of them: what it shows is the session as stored.
 */
class ReadSessionFromHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val healthConnectSync: HealthConnectSyncScheduler,
) {

    suspend operator fun invoke(sessionId: Long): Result<HealthConnectSessionRead> {
        // `runCatching` for a provider's failure, with a cancellation put back on its way, as the
        // other Health Connect use cases do. The availability check is inside it: it asks the
        // package manager, which can throw, and the recap is promised a `Result`.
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
            ?: return HealthConnectSessionRead(calories = CaloriesRead.NOT_FINISHED)
        return HealthConnectSessionRead(calories = readCalories(session, granted))
    }

    private suspend fun readCalories(
        session: WorkoutSession,
        granted: Set<HealthConnectAccess>,
    ): CaloriesRead {
        if (HealthConnectAccess.READ_TOTAL_CALORIES_BURNED !in granted) return CaloriesRead.NOT_PERMITTED
        if (!session.acceptsMeasuredCalories) return CaloriesRead.KEPT

        // Non-null for a finished row — `getFinished` reads only those. Held after the start, so a
        // finish a backwards clock stamped before it still has a span to read over.
        val completedAt = checkNotNull(session.completedAt) { "finished session ${session.id} has no completed_at" }
        val endedAt = completedAt.coerceAtLeast(session.createdAt + 1)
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

            // Refused by the row itself: the user saved a figure of their own while this read, or
            // the session was deleted meanwhile, which a second look tells apart.
            !sessions.storeMeasuredCalories(session.id, figure) ->
                if (sessions.getFinished(session.id) == null) CaloriesRead.NOT_FINISHED else CaloriesRead.KEPT

            else -> {
                if (!session.isImported) runCatching { healthConnectSync.requestSync(session.id) }
                CaloriesRead.STORED
            }
        }
    }

    /**
     * The package of the app that recorded an imported [session], so its figure is the one taken,
     * as the import takes it — or null for a session logged here, or when its record cannot be
     * read back: without [HealthConnectAccess.READ_EXERCISE], gone from Health Connect, or when
     * the provider fails that read.
     *
     * The row keeps the record's id and not its app, so the record is looked up again, by the
     * instant it started: the import stored that as the session's `created_at`. Only a preference
     * among the apps that measured the workout, so a failure here does not cost the calories read
     * that has already succeeded: the best-fitting app's figure is taken instead.
     */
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

/**
 * What one run of [ReadSessionFromHealthConnectUseCase] did, one field per kind of data it reads.
 */
data class HealthConnectSessionRead(val calories: CaloriesRead)

/** What [ReadSessionFromHealthConnectUseCase] did with a session's calories. */
enum class CaloriesRead {

    /** Another app's figure is now the session's, in place of what was there. */
    STORED,

    /** Another app's figure is the one already stored. Nothing written. */
    UNCHANGED,

    /**
     * The session holds a figure a measurement does not replace. Not read — or read, when the user
     * saved their own figure while it was, and nothing written.
     */
    KEPT,

    /** No other app recorded a figure that fits the session. Nothing written. */
    NOT_FOUND,

    /** [HealthConnectAccess.READ_TOTAL_CALORIES_BURNED] is not granted. Not read. */
    NOT_PERMITTED,

    /**
     * The session is still in progress, or gone. Not read — or read, when it was deleted while it
     * was, and nothing written.
     */
    NOT_FINISHED,
}
