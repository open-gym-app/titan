package com.titan.feature.session.summary

import com.titan.core.domain.fake.unused
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.PerformedSet
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import kotlinx.coroutines.CompletableDeferred

/**
 * Health Connect as the recap reads it when it opens: the calories and the heart rate other apps recorded, and nothing
 * else.
 */
class FakeSummaryHealthConnect(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var granted: Set<HealthConnectAccess> = HealthConnectAccess.entries.toSet(),
) : HealthConnect by unused() {

    /** What [readCalories] returns, whatever the window. */
    val caloriesRecords = mutableListOf<HealthConnectCaloriesRecord>()

    /** How many times [readCalories] was asked. */
    var caloriesReads = 0
        private set

    /** When set, [readCalories] waits on it before answering. */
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

    override val canRevokeAccess: Boolean = false
}

/** The local side of the recap's read, over the same [FakeSummarySessionStore] the screen draws from. */
class FakeSummaryHealthConnectSessions(private val store: FakeSummarySessionStore) :
    HealthConnectSessionRepository by unused() {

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
}
