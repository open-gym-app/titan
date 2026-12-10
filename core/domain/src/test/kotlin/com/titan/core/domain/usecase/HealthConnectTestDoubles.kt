package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectBodyRemoval
import com.titan.core.domain.healthconnect.HealthConnectBodyWrite
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository

/**
 * Health Connect as a list of records, with the two things a test needs to steer: whether it is
 * there, and what the user granted.
 */
class FakeHealthConnect(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var granted: Set<HealthConnectAccess> = HealthConnectAccess.entries.toSet(),
) : HealthConnect {

    /** Records other apps wrote, as [readSessions] will return them. */
    val records = mutableListOf<HealthConnectRecord>()

    /** Every [writeSession] call, in order. */
    val written = mutableListOf<Write>()

    /** Every read window asked for, as `from until`. */
    val reads = mutableListOf<LongRange>()

    /** Body records other apps wrote, as [readBodyReadings] will return them. */
    val bodyRecords = mutableListOf<HealthConnectBodyRecord>()

    /** Every figure [writeBodyReadings] was handed, in order. */
    val bodyWrites = mutableListOf<BodyWrite>()

    /** Every figure [deleteBodyReadings] was handed, in order. */
    val bodyDeletes = mutableListOf<BodyDelete>()

    /** How many times [writeBodyReadings] and [deleteBodyReadings] were called, together. */
    var bodyCalls = 0
        private set

    /** Every [writeCalories] call, in order. */
    val caloriesWrites = mutableListOf<CaloriesWrite>()

    /** Every [deleteCalories] call, as `sessionId to startedAt`, in order. */
    val caloriesDeletes = mutableListOf<Pair<Long, Long>>()

    /** Calories records, from other apps or this one, as [readCalories] will return them. */
    val caloriesRecords = mutableListOf<HealthConnectCaloriesRecord>()

    /** Every window [readCalories] was asked for, as `from until`. */
    val caloriesReads = mutableListOf<LongRange>()

    /** Thrown from [readCalories] alone, when set: sessions read and their calories refused. */
    var caloriesReadFailure: Throwable? = null

    /** Thrown from [readSessions] alone, when set: the calories readable and the sessions not. */
    var sessionsReadFailure: Throwable? = null

    /**
     * What [readHeartRate] answers for a window, keyed by `from until`; a window not in it has no
     * heart rate recorded.
     */
    val heartRates = mutableMapOf<LongRange, HealthConnectHeartRate>()

    /**
     * Every window [readHeartRate] was asked for, as `from until`, reads [heartRateReadFailure]
     * failed included; one [failure] refused is not counted, as with [caloriesReads].
     */
    val heartRateReads = mutableListOf<LongRange>()

    /** Thrown from [readHeartRate] alone, when set: everything else read and the heart rate refused. */
    var heartRateReadFailure: Throwable? = null

    /** Every [deleteSession] call, as `sessionId to startedAt`, in order. */
    val sessionDeletes = mutableListOf<Pair<Long, Long>>()

    /**
     * Every write and delete, in the order they were made, as `"write-session 7"`,
     * `"delete-calories 7"` and so on — for a test about which goes first.
     */
    val calls = mutableListOf<String>()

    /** Run after every [writeSession] and [writeCalories] — a test's way to act mid-sync. */
    var afterWrite: () -> Unit = {}

    /** Thrown from [writeCalories] alone, when set: a session written and its calories refused. */
    var caloriesFailure: Throwable? = null

    /** Thrown from [deleteSession] alone, when set: a session record the provider would not remove. */
    var sessionDeleteFailure: Throwable? = null

    /** Thrown from every write and read instead of answering, when set. */
    var failure: Throwable? = null

    var revoked = false
        private set

    override fun availability(): HealthConnectAvailability = availability

    override val permissions: Set<String> = setOf(READ_PERMISSION, WRITE_PERMISSION)

    override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) {
        failure?.let { throw it }
        bodyCalls++
        writes.forEach { bodyWrites += BodyWrite(it.measurementId, it.version, it.reading) }
    }

    override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) {
        failure?.let { throw it }
        bodyCalls++
        removals.forEach { bodyDeletes += BodyDelete(it.measurementId, it.measuredAt, it.metric) }
    }

    override suspend fun writeCalories(
        sessionId: Long,
        version: Long,
        calories: HealthConnectCalories,
    ) {
        (failure ?: caloriesFailure)?.let { throw it }
        caloriesWrites += CaloriesWrite(sessionId, version, calories)
        calls += "write-calories $sessionId"
        afterWrite()
    }

    override suspend fun deleteCalories(
        sessionId: Long,
        startedAt: Long,
    ) {
        failure?.let { throw it }
        caloriesDeletes += sessionId to startedAt
        calls += "delete-calories $sessionId"
    }

    override suspend fun deleteSession(
        sessionId: Long,
        startedAt: Long,
    ) {
        (failure ?: sessionDeleteFailure)?.let { throw it }
        sessionDeletes += sessionId to startedAt
        calls += "delete-session $sessionId"
    }

    override suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord> {
        (failure ?: caloriesReadFailure)?.let { throw it }
        caloriesReads += from until until
        // Overlapping the window, as the provider's time filter matches an interval record.
        return caloriesRecords.filter { it.startedAt < until && it.endedAt > from }
    }

    override suspend fun readHeartRate(
        from: Long,
        until: Long,
    ): HealthConnectHeartRate? {
        failure?.let { throw it }
        // Counted before it fails, so a test can tell how many reads were tried.
        heartRateReads += from until until
        heartRateReadFailure?.let { throw it }
        return heartRates[from until until]
    }

    override suspend fun readBodyReadings(
        metric: HealthConnectBodyMetric,
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<HealthConnectBodyRecord> {
        failure?.let { throw it }
        return bodyRecords.filter {
            it.reading.metric == metric &&
                it.reading.measuredAt in measuredFrom until measuredUntil
        }
    }

    override suspend fun grantedAccess(): Set<HealthConnectAccess> =
        if (availability == HealthConnectAvailability.AVAILABLE) granted else emptySet()

    override suspend fun writeSession(
        sessionId: Long,
        version: Long,
        session: HealthConnectSession,
    ) {
        failure?.let { throw it }
        written += Write(sessionId, version, session)
        calls += "write-session $sessionId"
        afterWrite()
    }

    override suspend fun readSessions(
        startedFrom: Long,
        startedUntil: Long,
    ): List<HealthConnectRecord> {
        (failure ?: sessionsReadFailure)?.let { throw it }
        reads += startedFrom until startedUntil
        return records.filter { it.session.startedAt in startedFrom until startedUntil }
    }

    override val canRevokeAccess: Boolean = true

    override suspend fun revokeAccess() {
        revoked = true
        granted = emptySet()
    }

    data class Write(
        val sessionId: Long,
        val version: Long,
        val session: HealthConnectSession,
    )

    data class BodyWrite(
        val measurementId: Long,
        val version: Long,
        val reading: HealthConnectBodyReading,
    )

    data class CaloriesWrite(
        val sessionId: Long,
        val version: Long,
        val calories: HealthConnectCalories,
    )

    data class BodyDelete(
        val measurementId: Long,
        val measuredAt: Long,
        val metric: HealthConnectBodyMetric,
    )

    companion object {
        const val READ_PERMISSION = "android.permission.health.READ_EXERCISE"
        const val WRITE_PERMISSION = "android.permission.health.WRITE_EXERCISE"
    }
}

/**
 * The local side, as a list of finished sessions with what their exercises were.
 *
 * Holds the unique-id rule `health_connect_id` holds in SQLite, so an import that tries to store a
 * record twice is caught here the way the database would catch it.
 */
class FakeHealthConnectSessionRepository : HealthConnectSessionRepository {

    val sessions = mutableListOf<FinishedSessionActivity>()

    /** Every batch [insertImported] was handed, whatever it kept. */
    val insertBatches = mutableListOf<List<WorkoutSession>>()

    /** Imported sessions the user deleted, as record id to start. */
    val deletedImports = mutableMapOf<String, Long>()

    /** Every window [getDeletedImportIds] was asked for, as `from until`. */
    val deletedImportReads = mutableListOf<LongRange>()

    private var nextId = 1_000L

    override suspend fun getFinished(sessionId: Long): FinishedSessionActivity? =
        sessions.firstOrNull { it.session.id == sessionId && !it.session.isInProgress }

    override suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<WorkoutSession> =
        sessions
            .map(FinishedSessionActivity::session)
            .filter { !it.isInProgress && it.createdAt in startedFrom until startedUntil }
            .sortedBy(WorkoutSession::createdAt)

    override suspend fun getDeletedImportIds(
        startedFrom: Long,
        startedUntil: Long,
    ): Set<String> {
        deletedImportReads += startedFrom until startedUntil
        return deletedImports.filterValues { it in startedFrom until startedUntil }.keys
    }

    override suspend fun insertImported(sessions: List<WorkoutSession>): Int {
        insertBatches += sessions
        var inserted = 0
        sessions.forEach { session ->
            require(session.healthConnectId != null) { "an imported session must carry its record id" }
            if (this.sessions.none { it.session.healthConnectId == session.healthConnectId }) {
                this.sessions += FinishedSessionActivity(session.copy(id = nextId++), emptyList())
                inserted++
            }
        }
        return inserted
    }

    /** Every [storeMeasuredCalories] call, as `sessionId to kilocalories`, in order. */
    val measuredCaloriesStores = mutableListOf<Pair<Long, Int>>()

    /** Run inside [storeMeasuredCalories] before it decides — a test's way to save a figure mid-read. */
    var beforeStoreMeasuredCalories: () -> Unit = {}

    override suspend fun storeMeasuredCalories(
        sessionId: Long,
        kilocalories: Int,
    ): Boolean {
        measuredCaloriesStores += sessionId to kilocalories
        beforeStoreMeasuredCalories()
        val index = sessions.indexOfFirst { it.session.id == sessionId && !it.session.isInProgress }
        if (index < 0 || !sessions[index].session.acceptsMeasuredCalories) return false
        val stored = sessions[index]
        sessions[index] = stored.copy(
            session = stored.session.copy(calories = kilocalories, caloriesSource = CalorieSource.HEALTH_CONNECT),
        )
        return true
    }

    /** Every [storeHeartRate] call, as `sessionId to heartRate`, in order. */
    val heartRateStores = mutableListOf<Pair<Long, SessionHeartRate>>()

    /** Run inside [storeHeartRate] before it writes — a test's way to remove the session mid-read. */
    var beforeStoreHeartRate: () -> Unit = {}

    override suspend fun storeHeartRate(
        sessionId: Long,
        heartRate: SessionHeartRate,
    ): Boolean {
        heartRateStores += sessionId to heartRate
        beforeStoreHeartRate()
        val index = sessions.indexOfFirst { it.session.id == sessionId && !it.session.isInProgress }
        if (index < 0) return false
        val stored = sessions[index]
        sessions[index] = stored.copy(
            session = stored.session.copy(heartRateAvg = heartRate.average, heartRateMax = heartRate.max),
        )
        return true
    }

    /** The sessions stored by [insertImported], in insertion order. */
    val imported: List<WorkoutSession> get() = sessions.map { it.session }.filter { it.isImported }
}

/**
 * The sync queue as a list of the sessions it was asked for, written or deleted. Set [failure]
 * for a queue that refuses the request.
 */
class RecordingHealthConnectSyncScheduler : HealthConnectSyncScheduler {

    val requested = mutableListOf<Long>()

    /** Every [requestDelete], as `sessionId to startedAt`, in order. */
    val deletes = mutableListOf<Pair<Long, Long>>()

    var failure: RuntimeException? = null

    override fun requestSync(sessionId: Long) {
        failure?.let { throw it }
        requested += sessionId
    }

    override fun requestDelete(
        sessionId: Long,
        startedAt: Long,
    ) {
        failure?.let { throw it }
        deletes += sessionId to startedAt
    }
}

/**
 * The version sequence in memory, as the app's keeps it on disk: at least what is asked for, and
 * above every version it has returned before.
 */
class FakeHealthConnectVersions : HealthConnectVersions {

    /** The last version returned, or null before the first. */
    var last: Long? = null

    override suspend fun next(atLeast: Long): Long {
        val next = last?.let { maxOf(atLeast, it + 1) } ?: atLeast
        last = next
        return next
    }
}
