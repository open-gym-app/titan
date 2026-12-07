package com.titan.core.data.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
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
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.MeasurementsToShare
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the queued body pass reports back to WorkManager — the mapping
 * [HealthConnectSyncWorkerTest] pins for sessions, held to here for body measurements. Whether to
 * write is `SyncBodyToHealthConnectUseCase`'s subject and tested there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class HealthConnectBodySyncWorkerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val healthConnect = BodyWritingHealthConnect()

    @Test
    fun `an entry that was written is a success`() {
        assertEquals(ListenableWorker.Result.success(), run())
        assertEquals(listOf(MEASUREMENT_ID), healthConnect.written)
    }

    @Test
    fun `a write that is not granted is a success, not a retry`() {
        healthConnect.granted = emptySet()

        assertEquals(ListenableWorker.Result.success(), run())
        assertTrue(healthConnect.written.isEmpty())
    }

    @Test
    fun `a provider that throws is retried, then dropped`() {
        healthConnect.failure = IllegalStateException("the provider went away")

        assertEquals(ListenableWorker.Result.retry(), run(runAttemptCount = 0))
        assertEquals(
            ListenableWorker.Result.failure(),
            run(runAttemptCount = HealthConnectBodySyncWorker.MAX_RUN_ATTEMPTS - 1),
        )
    }

    @Test
    fun `a write the provider refuses for want of a grant is a success, not a retry`() {
        // The grant was taken back between the use case's check and the write.
        healthConnect.failure = SecurityException("WRITE_WEIGHT not granted")

        assertEquals(ListenableWorker.Result.success(), run(runAttemptCount = 0))
    }

    @Test
    fun `a rate limit is waited out past the attempts a failure gets`() {
        healthConnect.failure = IllegalStateException("Rate limited request")

        assertEquals(
            ListenableWorker.Result.retry(),
            run(runAttemptCount = HealthConnectBodySyncWorker.MAX_RUN_ATTEMPTS - 1),
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            run(runAttemptCount = HealthConnectSyncWorker.MAX_RATE_LIMITED_ATTEMPTS - 1),
        )
    }

    @Test
    fun `a batch is one pass over every entry in it`() {
        // The second entry is gone: its pass removes its records, and the batch still succeeds.
        val result = run(
            measurementIds = longArrayOf(MEASUREMENT_ID, MEASUREMENT_ID + 1),
            measuredAts = longArrayOf(MEASURED_AT, MEASURED_AT),
        )

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(listOf(MEASUREMENT_ID), healthConnect.written)
        assertEquals(1, healthConnect.removalCalls)
    }

    @Test
    fun `a request missing its ids or its dates is dropped without asking Health Connect`() {
        assertEquals(ListenableWorker.Result.failure(), run(measurementIds = null))
        assertEquals(ListenableWorker.Result.failure(), run(measuredAts = null))
        assertEquals(ListenableWorker.Result.failure(), run(measurementIds = longArrayOf()))
        assertEquals(
            ListenableWorker.Result.failure(),
            run(measuredAts = longArrayOf(MEASURED_AT, MEASURED_AT)),
        )
        assertTrue(healthConnect.written.isEmpty())
    }

    private fun run(
        measurementIds: LongArray? = longArrayOf(MEASUREMENT_ID),
        measuredAts: LongArray? = longArrayOf(MEASURED_AT),
        runAttemptCount: Int = 0,
    ): ListenableWorker.Result {
        val sync = SyncBodyToHealthConnectUseCase(healthConnect, OneMeasurement()) { it }
        val input = listOfNotNull(
            measurementIds?.let { HealthConnectBodySyncWorker.KEY_MEASUREMENT_IDS to it },
            measuredAts?.let { HealthConnectBodySyncWorker.KEY_MEASURED_ATS to it },
        )
        val worker = TestListenableWorkerBuilder<HealthConnectBodySyncWorker>(context)
            .setInputData(workDataOf(*input.toTypedArray()))
            .setRunAttemptCount(runAttemptCount)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = HealthConnectBodySyncWorker(appContext, workerParameters, sync)
                },
            )
            .build()
        return runBlocking { worker.doWork() }
    }

    /** Health Connect as the measurement ids written to it, and how often it was asked to remove. */
    private class BodyWritingHealthConnect : HealthConnect {

        var granted: Set<HealthConnectAccess> = HealthConnectAccess.entries.toSet()
        var failure: Throwable? = null
        val written = mutableListOf<Long>()
        var removalCalls = 0

        override fun supportsSets(): Boolean = false

        override fun availability(): HealthConnectAvailability = HealthConnectAvailability.AVAILABLE

        override val permissions: Set<String> = emptySet()

        override suspend fun grantedAccess(): Set<HealthConnectAccess> = granted

        override suspend fun writeSession(
            sessionId: Long,
            version: Long,
            session: HealthConnectSession,
        ) = error("the body sync never writes a session")

        override suspend fun readSessions(
            startedFrom: Long,
            startedUntil: Long,
        ): List<HealthConnectRecord> = error("the sync never reads")

        override suspend fun readCalories(
            from: Long,
            until: Long,
        ): List<HealthConnectCaloriesRecord> = error("the sync never reads")

        override suspend fun readHeartRate(
            from: Long,
            until: Long,
        ): HealthConnectHeartRate? = error("the sync never reads")

        override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) {
            failure?.let { throw it }
            writes.forEach { if (it.measurementId !in written) written += it.measurementId }
        }

        override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) {
            failure?.let { throw it }
            removalCalls++
        }

        override suspend fun writeCalories(
            sessionId: Long,
            version: Long,
            calories: HealthConnectCalories,
        ) = error("the body sync never writes calories")

        override suspend fun deleteCalories(
            sessionId: Long,
            startedAt: Long,
        ) = error("the body sync never deletes calories")

        override suspend fun deleteSession(
            sessionId: Long,
            startedAt: Long,
        ) = error("the body sync never deletes a session")

        override suspend fun writeSetFigures(
            sessionId: Long,
            sessionStartedAt: Long,
            version: Long,
            figures: List<HealthConnectSetFigure>,
        ) = error("the body sync never writes set figures")

        override suspend fun readSetFigureIds(
            metric: HealthConnectSetMetric,
            sessionId: Long,
            sessionStartedAt: Long,
            sessionEndedAt: Long,
        ): Set<Long> = error("the body sync never reads set figures")

        override suspend fun deleteSetFigures(
            metric: HealthConnectSetMetric,
            sessionId: Long,
            sessionStartedAt: Long,
            setIds: Set<Long>,
        ) = error("the body sync never deletes set figures")

        override suspend fun readBodyReadings(
            metric: HealthConnectBodyMetric,
            measuredFrom: Long,
            measuredUntil: Long,
        ): List<HealthConnectBodyRecord> = error("the sync never reads")

        override val canRevokeAccess: Boolean = true

        override suspend fun revokeAccess() = Unit
    }

    /** The one entry [MEASUREMENT_ID], a weight and a body fat. */
    private class OneMeasurement : BodyMeasurementRepository {

        private val entry = BodyMeasurement(
            id = MEASUREMENT_ID,
            weight = 80_000_000L,
            bodyFat = 150,
            createdAt = MEASURED_AT,
            updatedAt = MEASURED_AT,
        )

        override suspend fun get(id: Long): BodyMeasurement? = entry.takeIf { id == MEASUREMENT_ID }

        override fun getAll(): Flow<List<BodyMeasurement>> = flowOf(listOf(entry))

        override fun getLatest(): Flow<BodyMeasurement?> = flowOf(entry)

        override suspend fun getMeasuredBetween(
            measuredFrom: Long,
            measuredUntil: Long,
        ): List<BodyMeasurement> = error("the sync never imports")

        override suspend fun insert(measurement: BodyMeasurement): Long = error("the sync never writes the history")

        override suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord> =
            error("the sync never imports")

        override suspend fun countToShare(measuredFrom: Long): MeasurementsToShare =
            error("the sync never shares the past")

        override suspend fun getToShare(
            measuredFrom: Long,
            withWeight: Boolean,
            withBodyFat: Boolean,
            beforeMeasuredAt: Long,
            beforeId: Long,
            limit: Int,
        ): List<BodyMeasurement> = error("the sync never shares the past")

        override suspend fun saveHealthConnectImport(
            added: List<BodyMeasurement>,
            completed: List<BodyMeasurement>,
            records: List<HealthConnectBodyRecord>,
            forgetBefore: Long,
        ) = error("the sync never imports")

        override suspend fun update(measurement: BodyMeasurement) = error("the sync never writes the history")

        override suspend fun delete(id: Long) = error("the sync never writes the history")
    }

    private companion object {
        const val MEASUREMENT_ID = 3L
        const val MEASURED_AT = 10_000_000L
    }
}
