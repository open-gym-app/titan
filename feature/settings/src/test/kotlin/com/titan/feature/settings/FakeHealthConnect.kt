package com.titan.feature.settings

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

/**
 * Health Connect with the three things a screen test steers: whether it is there, what is
 * granted, and what other apps saved.
 */
class FakeHealthConnect(
    var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    var granted: Set<HealthConnectAccess> = emptySet(),
) : HealthConnect {

    var setsSupported = false

    val records = mutableListOf<HealthConnectRecord>()

    val bodyRecords = mutableListOf<HealthConnectBodyRecord>()

    /** Thrown from every suspending call when set. */
    var failure: Throwable? = null

    var revokeCount = 0
        private set

    override fun supportsSets(): Boolean = setsSupported

    override fun availability(): HealthConnectAvailability = availability

    override val permissions: Set<String> = setOf(READ, WRITE)

    override suspend fun grantedAccess(): Set<HealthConnectAccess> {
        failure?.let { throw it }
        return if (availability == HealthConnectAvailability.AVAILABLE) granted else emptySet()
    }

    override suspend fun writeSession(
        sessionId: Long,
        version: Long,
        session: HealthConnectSession,
    ) {
        failure?.let { throw it }
    }

    override suspend fun readSessions(
        startedFrom: Long,
        startedUntil: Long,
    ): List<HealthConnectRecord> {
        failure?.let { throw it }
        return records.filter { it.session.startedAt in startedFrom until startedUntil }
    }

    /** Calories records, as [readCalories] will return them whatever the window. */
    val caloriesRecords = mutableListOf<HealthConnectCaloriesRecord>()

    override suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord> {
        failure?.let { throw it }
        return caloriesRecords.filter { it.startedAt < until && it.endedAt > from }
    }

    /** What [readHeartRate] returns, whatever the window: null for nothing recorded. */
    var heartRate: HealthConnectHeartRate? = null

    override suspend fun readHeartRate(
        from: Long,
        until: Long,
    ): HealthConnectHeartRate? {
        failure?.let { throw it }
        return heartRate
    }

    override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) {
        failure?.let { throw it }
    }

    override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) {
        failure?.let { throw it }
    }

    override suspend fun writeCalories(
        sessionId: Long,
        version: Long,
        calories: HealthConnectCalories,
    ) {
        failure?.let { throw it }
    }

    override suspend fun deleteCalories(
        sessionId: Long,
        startedAt: Long,
    ) {
        failure?.let { throw it }
    }

    override suspend fun writeSetFigures(
        sessionId: Long,
        sessionStartedAt: Long,
        version: Long,
        figures: List<HealthConnectSetFigure>,
    ) {
        failure?.let { throw it }
    }

    override suspend fun readSetFigureIds(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): Set<Long> {
        failure?.let { throw it }
        return emptySet()
    }

    override suspend fun deleteSetFigures(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        setIds: Set<Long>,
    ) {
        failure?.let { throw it }
    }

    override suspend fun deleteSession(
        sessionId: Long,
        startedAt: Long,
    ) {
        failure?.let { throw it }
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

    /** False plays Android 14 and up, where the app cannot take its own grant back at once. */
    override var canRevokeAccess: Boolean = true

    override suspend fun revokeAccess() {
        check(canRevokeAccess) { "revoking from Android 14 only takes effect when the process dies" }
        failure?.let { throw it }
        revokeCount++
        granted = emptySet()
    }

    companion object {
        const val READ = "android.permission.health.READ_EXERCISE"
        const val WRITE = "android.permission.health.WRITE_EXERCISE"
    }
}
