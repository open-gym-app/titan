package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.MeasuredCalories
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration.Companion.days

/**
 * Brings the last [WINDOW_DAYS] days of exercise sessions other apps wrote to Health Connect into
 * the local history.
 *
 * Each becomes a finished session with no exercises and no sets — see
 * [WorkoutSession.healthConnectId] for what that row is and what it does not earn.
 *
 * ### With the calories its app recorded
 *
 * Where [HealthConnectAccess.READ_TOTAL_CALORIES_BURNED] is granted, each session comes in with
 * the calories recorded over its span, marked [CalorieSource.HEALTH_CONNECT]: the figure of the
 * app that recorded the session, if its records fit the span well enough to stand for the workout,
 * and otherwise of the app whose records fit it best (see [MeasuredCalories]). Titan's own records are
 * not read back, and two apps' figures are never added together. One read covers every session
 * of the import, rather than one read per session.
 *
 * The calories are a second read, and a refusal there is not a reason to leave the workouts out:
 * without the permission, or when the read fails, the sessions come in without a figure.
 * [ReadSessionFromHealthConnectUseCase] fills one in when the session's recap is opened — as it
 * does for a session imported before its app had synced its calories.
 *
 * ### And its heart rate
 *
 * Where [HealthConnectAccess.READ_HEART_RATE] is granted, each session also comes in with the
 * average and highest heart rate recorded over its span ([HealthConnect.readHeartRate]). That is
 * one aggregate per session rather than one read for all of them: each session has its own span,
 * and Health Connect works the figures out where the samples are, so a month of them is never
 * paged through. As with the calories, a refusal leaves the workouts to come in without it, and so
 * does a failure — the first read that fails ends the rest, since what failed one call into the
 * provider mostly fails the next — and the recap fills it in later.
 *
 * ### Thirty days
 *
 * Health Connect lets an app read, by default, only what was written in the thirty days before it
 * was first granted read access. A longer window would return the same records and suggest an
 * import that reaches further back than it can.
 *
 * ### What is skipped
 *
 * A record is not imported when it is:
 *
 * 1. **Titan's own.** [SyncToHealthConnectUseCase] wrote it from a session that is, or was, in
 *    the local history; importing it would put a hollow copy beside the real one.
 * 2. **Already imported.** Its id is on a row already — this is what makes a second import of
 *    the same month a no-op.
 * 3. **Imported once and deleted since.** The user deleted the session it became, and
 *    [DeleteSessionUseCase] kept its id ([HealthConnectSessionRepository.getDeletedImportIds]).
 *    The record is still in Health Connect — it is the other app's, and deleting a session here
 *    leaves it alone — so without that memory every import would bring the session back. Its
 *    record still counts as the workout for rule 5, so another app's copy of it stays out too.
 * 4. **A duplicate of a session with sets.** A session logged here, or imported from a file,
 *    started at the same instant — a run on Titan's treadmill exercise and the watch's record of
 *    it are one workout. The type is not compared: what [WorkoutActivity.of] works out from a
 *    session's exercises need not be the label another app gives the same workout. Another app
 *    says [WorkoutActivity.WEIGHTLIFTING] where Titan says [WorkoutActivity.STRENGTH_TRAINING],
 *    and [WorkoutActivity.RUNNING] for a run with a cool-down walk, which Titan calls
 *    [WorkoutActivity.OTHER]; comparing the two would put an empty row beside the session.
 *    That row is also what a file import
 *    replaces (`ImportHistoryUseCase`), so it would come back at every import from here and go
 *    again at every file import.
 * 5. **A duplicate by start time and type.** A session imported from here started at the same
 *    instant and was the same [WorkoutActivity]. That is two apps recording one workout, and it is
 *    kept once. Records within one import are checked against each other the same way. The type
 *    is compared here because both sides carry the label an app gave them, and two apps that
 *    disagree on it recorded two workouts.
 *
 * Exact to the millisecond, deliberately. A looser match — the same minute — would merge two
 * short sessions somebody really did start back to back, and the cost of the opposite mistake is a
 * second, empty row in the history.
 *
 * ### Refusals
 *
 * As [SyncToHealthConnectUseCase]: [HealthConnectError.Unavailable] and
 * [HealthConnectError.NotPermitted] in the [Result], and anything the provider or the database
 * throws there too, except a cancellation.
 */
class ImportFromHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val clock: Clock = Clock.SYSTEM,
) {

    suspend operator fun invoke(): Result<HealthConnectImport> {
        // `runCatching` for a provider's failure, with the one thing it gets wrong put right: a
        // cancellation is not a failure, and a caller whose scope has gone must not be told the
        // call came back. The availability check is inside it too — it asks the package
        // manager, which can throw, and the screen is promised a `Result`, not an exception.
        return runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                import()
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    private suspend fun import(): Result<HealthConnectImport> {
        val granted = healthConnect.grantedAccess()
        if (HealthConnectAccess.READ_EXERCISE !in granted) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.READ_EXERCISE))
        }

        val now = clock.nowMillis()
        val from = now - WINDOW_DAYS.days.inWholeMilliseconds
        // `now + 1` so a record starting this very millisecond is in the half-open range. The
        // local side uses the same bounds, so the two lists cover the same span.
        val records = healthConnect.readSessions(startedFrom = from, startedUntil = now + 1)
        val local = sessions.getFinishedStartedBetween(startedFrom = from, startedUntil = now + 1)

        val (fromHere, withSets) = local.partition(WorkoutSession::isImported)
        val deletedIds = sessions.getDeletedImportIds(startedFrom = from, startedUntil = now + 1)
        val importedIds = fromHere.mapNotNullTo(HashSet()) { it.healthConnectId }
        importedIds += deletedIds
        val setStarts = withSets.mapTo(HashSet()) { it.createdAt }
        // Every imported row carries the type Health Connect gave it; one without would be a row
        // no import wrote, and has nothing to compare by type.
        val seen = fromHere.mapNotNullTo(HashSet()) { session ->
            session.healthConnectActivity?.let { DuplicateKey(session.createdAt, it) }
        }
        // A deleted import's record is still in Health Connect, and still the workout a second
        // app's record of it duplicates: without its key here, the copy the first import passed
        // over as a duplicate would come in now, and the deleted session with it.
        records.filter { it.id in deletedIds }
            .mapTo(seen) { DuplicateKey(it.session.startedAt, it.session.activity) }

        val fresh = records
            .sortedBy { it.session.startedAt }
            .filter { record ->
                !record.writtenByThisApp &&
                    record.id !in importedIds &&
                    record.session.startedAt !in setStarts &&
                    seen.add(DuplicateKey(record.session.startedAt, record.session.activity))
            }

        if (fresh.isEmpty()) return Result.success(HealthConnectImport(imported = 0, skipped = records.size))

        val calories = if (HealthConnectAccess.READ_TOTAL_CALORIES_BURNED in granted) {
            readCalories(from = fresh.first().session.startedAt, until = fresh.maxOf { it.session.endedAt })
        } else {
            emptyList()
        }
        val heartRates = if (HealthConnectAccess.READ_HEART_RATE in granted) readHeartRates(fresh) else emptyMap()
        val inserted = sessions.insertImported(fresh.map { it.toSession(now, calories, heartRates[it.id]) })
        return Result.success(HealthConnectImport(imported = inserted, skipped = records.size - inserted))
    }

    /**
     * Every calories record over the sessions being imported, or none when they cannot be read —
     * see "With the calories its app recorded" for why a failure here does not fail the import.
     */
    private suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord> =
        try {
            healthConnect.readCalories(from = from, until = until)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            emptyList()
        }

    /**
     * The heart rate recorded over each of [records], by record id, for those that have one — and
     * none past the first read that fails. See "And its heart rate".
     */
    private suspend fun readHeartRates(records: List<HealthConnectRecord>): Map<String, SessionHeartRate> {
        val heartRates = HashMap<String, SessionHeartRate>()
        for (record in records) {
            val read = try {
                healthConnect.readHeartRate(from = record.session.startedAt, until = record.session.endedAt)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                break
            }
            read?.forSession?.let { heartRates[record.id] = it }
        }
        return heartRates
    }

    private fun HealthConnectRecord.toSession(
        now: Long,
        calories: List<HealthConnectCaloriesRecord>,
        heartRate: SessionHeartRate?,
    ): WorkoutSession {
        val measured = MeasuredCalories.of(
            calories,
            startedAt = session.startedAt,
            endedAt = session.endedAt,
            recordedBy = origin,
        )
        return WorkoutSession(
            // Normalised as every other name is: Health Connect allows a blank title, and a blank
            // name here would stop the history drawing the date-derived one.
            name = WorkoutSession.normalizeName(session.title),
            notes = session.notes?.takeIf(String::isNotBlank),
            createdAt = session.startedAt,
            completedAt = session.endedAt,
            lastActiveAt = session.endedAt,
            isInProgress = false,
            updatedAt = now,
            healthConnectId = id,
            healthConnectActivity = session.activity,
            calories = measured,
            caloriesSource = measured?.let { CalorieSource.HEALTH_CONNECT },
            heartRateAvg = heartRate?.average,
            heartRateMax = heartRate?.max,
        )
    }

    private data class DuplicateKey(
        val startedAt: Long,
        val activity: WorkoutActivity,
    )

    companion object {
        /** How far back an import reaches. See the class documentation for why this far. */
        const val WINDOW_DAYS = 30
    }
}

/**
 * What one run of [ImportFromHealthConnectUseCase] did.
 *
 * @property imported sessions added to the history.
 * @property skipped records read and not added: Titan's own, already imported, deleted since, or
 *   duplicates.
 */
data class HealthConnectImport(
    val imported: Int,
    val skipped: Int,
)
