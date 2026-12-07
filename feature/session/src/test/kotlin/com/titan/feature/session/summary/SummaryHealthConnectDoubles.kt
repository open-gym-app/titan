package com.titan.feature.session.summary

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectBodyRemoval
import com.titan.core.domain.healthconnect.HealthConnectBodyWrite
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.healthconnect.PerformedSet
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.SessionsToShare
import kotlinx.coroutines.CompletableDeferred

/**
 * Health Connect as the recap reads it when it opens: the calories and the heart rate other apps
 * recorded, and nothing else. Everything the recap never asks of it fails, so a test that reaches
 * it says so.
 */
class FakeSummaryHealthConnect(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var granted: Set<HealthConnectAccess> = HealthConnectAccess.entries.toSet(),
) : HealthConnect {

    /** What [readCalories] returns, whatever the window. */
    val caloriesRecords = mutableListOf<HealthConnectCaloriesRecord>()

    /** How many times [readCalories] was asked. */
    var caloriesReads = 0
        private set

    /** When set, [readCalories] waits on it before answering, so a test can act mid-read. */
    var readGate: CompletableDeferred<Unit>? = null

    /** What [readHeartRate] returns, whatever the window: null for nothing recorded. */
    var heartRate: HealthConnectHeartRate? = null

    /** How many times [readHeartRate] was asked. */
    var heartRateReads = 0
        private set

    override fun supportsSets(): Boolean = false

    override fun availability(): HealthConnectAvailability = availability

    override val permissions: Set<String> = emptySet()

    override suspend fun grantedAccess(): Set<HealthConnectAccess> =
        if (availability == HealthConnectAvailability.AVAILABLE) granted else emptySet()

    override suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord> {
        caloriesReads++
        readGate?.await()
        return caloriesRecords.toList()
    }

    override suspend fun readHeartRate(
        from: Long,
        until: Long,
    ): HealthConnectHeartRate? {
        heartRateReads++
        return heartRate
    }

    override suspend fun writeSession(
        sessionId: Long,
        version: Long,
        session: HealthConnectSession,
    ) = unsupported()

    override suspend fun deleteSession(
        sessionId: Long,
        startedAt: Long,
    ) = unsupported()

    override suspend fun writeCalories(
        sessionId: Long,
        version: Long,
        calories: HealthConnectCalories,
    ) = unsupported()

    override suspend fun deleteCalories(
        sessionId: Long,
        startedAt: Long,
    ) = unsupported()

    override suspend fun writeSetFigures(
        sessionId: Long,
        sessionStartedAt: Long,
        version: Long,
        figures: List<HealthConnectSetFigure>,
    ) = unsupported()

    override suspend fun readSetFigureIds(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): Set<Long> = unsupported()

    override suspend fun deleteSetFigures(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        setIds: Set<Long>,
    ) = unsupported()

    override suspend fun readSessions(
        startedFrom: Long,
        startedUntil: Long,
    ): List<HealthConnectRecord> = unsupported()

    override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) = unsupported()

    override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) = unsupported()

    override suspend fun readBodyReadings(
        metric: HealthConnectBodyMetric,
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<HealthConnectBodyRecord> = unsupported()

    override val canRevokeAccess: Boolean = false

    override suspend fun revokeAccess() = unsupported()

    private fun unsupported(): Nothing = error("the recap only reads calories and heart rate from Health Connect")
}

/**
 * The local side of the recap's read, over the same [FakeSummarySessionStore] the screen draws
 * from — so a figure stored here reaches the screen the way Room's re-read would carry it.
 */
class FakeSummaryHealthConnectSessions(private val store: FakeSummarySessionStore) : HealthConnectSessionRepository {

    override suspend fun getFinished(sessionId: Long): FinishedSessionActivity? =
        store.stored(sessionId)
            ?.takeIf { !it.isInProgress && it.completedAt != null }
            ?.let { FinishedSessionActivity(it, emptyList()) }

    override suspend fun getPerformedSets(sessionId: Long): List<PerformedSet> = emptyList()

    override suspend fun getCardioSets(sessionId: Long): List<WorkoutSet> = emptyList()

    override suspend fun storeMeasuredCalories(
        sessionId: Long,
        kilocalories: Int,
    ): Boolean {
        val session = store.stored(sessionId)
            ?.takeIf { !it.isInProgress && it.completedAt != null && it.acceptsMeasuredCalories }
            ?: return false
        store.update(session.copy(calories = kilocalories, caloriesSource = CalorieSource.HEALTH_CONNECT))
        return true
    }

    override suspend fun storeHeartRate(
        sessionId: Long,
        heartRate: SessionHeartRate,
    ): Boolean {
        val session = store.stored(sessionId)?.takeIf { it.completedAt != null } ?: return false
        store.update(session.copy(heartRateAvg = heartRate.average, heartRateMax = heartRate.max))
        return true
    }

    override suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<WorkoutSession> = error("the recap never imports")

    override suspend fun getDeletedImportIds(
        startedFrom: Long,
        startedUntil: Long,
    ): Set<String> = error("the recap never imports")

    override suspend fun insertImported(sessions: List<WorkoutSession>): Int = error("the recap never imports")

    override suspend fun countToShare(startedFrom: Long): SessionsToShare = error("the recap never shares the past")

    override suspend fun getToShare(
        startedFrom: Long,
        includeFromFiles: Boolean,
        beforeStartedAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<WorkoutSession> = error("the recap never shares the past")
}
