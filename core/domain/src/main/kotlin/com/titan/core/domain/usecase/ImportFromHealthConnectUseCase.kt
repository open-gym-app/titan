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

/** Brings the last [WINDOW_DAYS] days of exercise sessions other apps wrote to Health Connect into the local history. */
class ImportFromHealthConnectUseCase(
    private val healthConnect: HealthConnect,
    private val sessions: HealthConnectSessionRepository,
    private val clock: Clock = Clock.SYSTEM,
) {

    suspend operator fun invoke(): Result<HealthConnectImport> {
        // Cancellation is rethrown; any other failure is returned.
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
        val records = healthConnect.readSessions(startedFrom = from, startedUntil = now + 1)
        val local = sessions.getFinishedStartedBetween(startedFrom = from, startedUntil = now + 1)

        val (fromHere, withSets) = local.partition(WorkoutSession::isImported)
        val deletedIds = sessions.getDeletedImportIds(startedFrom = from, startedUntil = now + 1)
        val importedIds = fromHere.mapNotNullTo(HashSet()) { it.healthConnectId }
        importedIds += deletedIds
        val setStarts = withSets.mapTo(HashSet()) { it.createdAt }
        val seen = fromHere.mapNotNullTo(HashSet()) { session ->
            session.healthConnectActivity?.let { DuplicateKey(session.createdAt, it) }
        }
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

    /** Every calories record over the sessions being imported, or none when they cannot be read. */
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
     * The heart rate recorded over each of [records], by record id, for those that have one — and none past the first
     * read that fails.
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
        /** How far back an import reaches. */
        const val WINDOW_DAYS = 30
    }
}

/**
 * What one run of [ImportFromHealthConnectUseCase] did.
 *
 * @property imported sessions added to the history.
 * @property skipped records read and not added: Titan's own, already imported, deleted since, or duplicates.
 */
data class HealthConnectImport(
    val imported: Int,
    val skipped: Int,
)
