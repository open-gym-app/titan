package com.titan.core.data.healthconnect

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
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
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass

/**
 * [HealthConnect] over the Jetpack client — the one class in the app that talks to the provider.
 *
 * ### Asked every time, cached never
 *
 * Availability and the grant are both read when an operation runs, as
 * [com.titan.core.data.notification.AndroidNotificationPermission] reads the notification grant:
 * Health Connect can be installed, updated or uninstalled, and access revoked from its own
 * settings, all while this process is alive and with no callback to say so. The client itself is
 * created on first use and kept, which is what `getOrCreate` is for — but only once the status
 * check has said there is a provider to bind to, because creating it on a device without one
 * throws.
 */
@Singleton
class HealthConnectAdapter @Inject constructor(@param:ApplicationContext private val context: Context) :
    HealthConnect {

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    /** Each [HealthConnectAccess] as the platform permission it stands for. */
    private val permissionFor: Map<HealthConnectAccess, String> =
        HealthConnectAccess.entries.associateWith { access ->
            when (access) {
                HealthConnectAccess.READ_EXERCISE -> HealthPermission.getReadPermission(ExerciseSessionRecord::class)

                HealthConnectAccess.WRITE_EXERCISE -> HealthPermission.getWritePermission(ExerciseSessionRecord::class)

                HealthConnectAccess.READ_WEIGHT -> HealthPermission.getReadPermission(WeightRecord::class)

                HealthConnectAccess.WRITE_WEIGHT -> HealthPermission.getWritePermission(WeightRecord::class)

                HealthConnectAccess.READ_BODY_FAT -> HealthPermission.getReadPermission(BodyFatRecord::class)

                HealthConnectAccess.WRITE_BODY_FAT -> HealthPermission.getWritePermission(BodyFatRecord::class)

                HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED -> HealthPermission.getWritePermission(
                    TotalCaloriesBurnedRecord::class,
                )

                HealthConnectAccess.READ_TOTAL_CALORIES_BURNED -> HealthPermission.getReadPermission(
                    TotalCaloriesBurnedRecord::class,
                )

                HealthConnectAccess.WRITE_DISTANCE -> HealthPermission.getWritePermission(DistanceRecord::class)

                HealthConnectAccess.WRITE_ELEVATION_GAINED -> HealthPermission.getWritePermission(
                    ElevationGainedRecord::class,
                )

                HealthConnectAccess.WRITE_STEPS -> HealthPermission.getWritePermission(StepsRecord::class)

                HealthConnectAccess.READ_HEART_RATE -> HealthPermission.getReadPermission(HeartRateRecord::class)
            }
        }

    override val permissions: Set<String> = permissionFor.values.toSet()

    override fun availability(): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.NOT_INSTALLED
            else -> HealthConnectAvailability.UNSUPPORTED
        }

    override fun supportsSets(): Boolean =
        availability() == HealthConnectAvailability.AVAILABLE &&
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_EXERCISE_SESSION_IMPROVEMENTS) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    override suspend fun grantedAccess(): Set<HealthConnectAccess> {
        if (availability() != HealthConnectAvailability.AVAILABLE) return emptySet()
        val granted = client.permissionController.getGrantedPermissions()
        return permissionFor.filterValues { it in granted }.keys
    }

    override suspend fun writeSession(
        sessionId: Long,
        version: Long,
        session: HealthConnectSession,
    ) {
        // The zone the phone is in now, which is the zone the workout that has just ended was
        // done in. The rare exception — a session finished from history after a flight — is
        // stamped with the wrong offset and the right instants, and the instants are the record.
        client.insertRecords(listOf(session.toRecord(sessionId, version, ZoneId.systemDefault())))
    }

    override suspend fun deleteSession(
        sessionId: Long,
        startedAt: Long,
    ) {
        // By client record id, as `deleteCalories` does: the key `writeSession` wrote under, which
        // names only a record this app wrote, and deletes nothing when there is none behind it.
        client.deleteRecords(
            recordType = ExerciseSessionRecord::class,
            recordIdsList = emptyList(),
            clientRecordIdsList = listOf(clientRecordIdFor(sessionId, startedAt)),
        )
    }

    override suspend fun writeCalories(
        sessionId: Long,
        version: Long,
        calories: HealthConnectCalories,
    ) {
        // The zone the phone is in now, for `writeSession`'s reason, so the two records agree.
        client.insertRecords(listOf(calories.toRecord(sessionId, version, ZoneId.systemDefault())))
    }

    override suspend fun deleteCalories(
        sessionId: Long,
        startedAt: Long,
    ) {
        // By client record id, as `deleteBodyReading` does: it only ever names a record this app
        // wrote, and an id with no record behind it deletes nothing.
        client.deleteRecords(
            recordType = TotalCaloriesBurnedRecord::class,
            recordIdsList = emptyList(),
            clientRecordIdsList = listOf(caloriesClientRecordIdFor(sessionId, startedAt)),
        )
    }

    override suspend fun writeSetFigures(
        sessionId: Long,
        sessionStartedAt: Long,
        version: Long,
        figures: List<HealthConnectSetFigure>,
    ) {
        // One call for every set, so a session's figures land together or not at all, in the zone
        // the phone is in now, for `writeSession`'s reason.
        val zone = ZoneId.systemDefault()
        client.insertRecords(figures.map { it.toRecord(sessionId, sessionStartedAt, version, zone) })
    }

    override suspend fun readSetFigureIds(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): Set<Long> {
        // Filtered to this app's own records, and that filter is what makes the read allowed at
        // all: the sync runs in the background and holds no read permission for these types, and
        // Health Connect then lets an app read only what it wrote itself, refusing any read that
        // does not name exactly its own package. The time filter matches records that overlap the
        // session, and every set's record lies inside it; the key keeps the session's own.
        val origin = setOf(DataOrigin(context.packageName))
        val records = readAll(metric.recordType, sessionStartedAt, sessionEndedAt, origin)
        return records.mapNotNullTo(mutableSetOf()) {
            setIdOf(it.metadata.clientRecordId, metric, sessionId, sessionStartedAt)
        }
    }

    override suspend fun deleteSetFigures(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        setIds: Set<Long>,
    ) {
        // By client record id, as `deleteCalories` does: each names only a record this app wrote.
        client.deleteRecords(
            recordType = metric.recordType,
            recordIdsList = emptyList(),
            clientRecordIdsList = setIds.map { setFigureClientRecordIdFor(metric, sessionId, sessionStartedAt, it) },
        )
    }

    override suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord> {
        val ownPackage = context.packageName
        // The filter matches a record that overlaps the range, which is the contract: a figure
        // that began before the session and runs into it is part of what another app measured.
        return readAll(TotalCaloriesBurnedRecord::class, from, until).map { it.toDomain(ownPackage) }
    }

    override suspend fun readHeartRate(
        from: Long,
        until: Long,
    ): HealthConnectHeartRate? {
        // Every app's samples together, with no origin filter: Titan writes no heart rate, so
        // there is nothing of its own to leave out. A sample is counted when it falls in the
        // range, whichever record holds it.
        val result = client.aggregate(
            AggregateRequest(
                metrics = setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX),
                timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(from), Instant.ofEpochMilli(until)),
            ),
        )
        return heartRateOf(averageBpm = result[HeartRateRecord.BPM_AVG], maxBpm = result[HeartRateRecord.BPM_MAX])
    }

    override suspend fun readSessions(
        startedFrom: Long,
        startedUntil: Long,
    ): List<HealthConnectRecord> {
        val records = readAll(ExerciseSessionRecord::class, startedFrom, startedUntil)

        // The filter matches a session that *overlaps* the range; the contract is one that
        // *starts* in it, so a workout begun the evening before the window opened is left out.
        return records
            .map { it.toDomain(ownPackage = context.packageName) }
            .filter { it.session.startedAt in startedFrom until startedUntil }
    }

    override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) {
        // The zone the phone is in now, for `writeSession`'s reason: the instant is the record.
        val zone = ZoneId.systemDefault()
        writes.chunked(MAX_RECORDS_PER_CALL).forEach { chunk ->
            client.insertRecords(
                chunk.map { (measurementId, version, reading) ->
                    when (reading.metric) {
                        HealthConnectBodyMetric.WEIGHT -> reading.toWeightRecord(measurementId, version, zone)
                        HealthConnectBodyMetric.BODY_FAT -> reading.toBodyFatRecord(measurementId, version, zone)
                    }
                },
            )
        }
    }

    override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) {
        // By client record id, which only ever names a record this app wrote; an id with no
        // record behind it — a figure the entry never had — is no error, and deletes nothing.
        // One call per record type, since a delete names the type its ids belong to.
        removals.groupBy { it.metric }.forEach { (metric, ofMetric) ->
            ofMetric.chunked(MAX_RECORDS_PER_CALL).forEach { chunk ->
                client.deleteRecords(
                    recordType = metric.recordType,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = chunk.map { bodyClientRecordIdFor(metric, it.measurementId, it.measuredAt) },
                )
            }
        }
    }

    override suspend fun readBodyReadings(
        metric: HealthConnectBodyMetric,
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<HealthConnectBodyRecord> {
        val ownPackage = context.packageName
        // A reading is an instant, so the filter's range is the contract's: no overlap to trim.
        return when (metric) {
            HealthConnectBodyMetric.WEIGHT ->
                readAll(WeightRecord::class, measuredFrom, measuredUntil).map { it.toDomain(ownPackage) }

            HealthConnectBodyMetric.BODY_FAT ->
                readAll(BodyFatRecord::class, measuredFrom, measuredUntil).map { it.toDomain(ownPackage) }
        }
    }

    /**
     * Every [type] record in `[from, until)`, page after page — from the apps in [origins], or
     * from every app when it is empty.
     *
     * The last page is told by a token that is null *or empty*: the provider on Android 12 and 13
     * answers the end of the records with `""`, which, passed back as a token, would ask for the
     * first page again.
     */
    private suspend fun <T : Record> readAll(
        type: KClass<T>,
        from: Long,
        until: Long,
        origins: Set<DataOrigin> = emptySet(),
    ): List<T> {
        val filter = TimeRangeFilter.between(Instant.ofEpochMilli(from), Instant.ofEpochMilli(until))
        val records = mutableListOf<T>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = type,
                    timeRangeFilter = filter,
                    dataOriginFilter = origins,
                    pageSize = PAGE_SIZE,
                    pageToken = pageToken,
                ),
            )
            records += response.records
            pageToken = response.pageToken
        } while (!pageToken.isNullOrEmpty())
        return records
    }

    // From Android 14 the client's revokeAllPermissions calls revokeSelfPermissionsOnKill: the
    // grant goes when the process does, not when the call returns.
    override val canRevokeAccess: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    override suspend fun revokeAccess() {
        // Refused rather than scheduled: a revocation that lands at some later process death
        // would also undo whatever the user granted again in the meantime.
        check(canRevokeAccess) { "revoking from Android 14 only takes effect when the process dies" }
        if (availability() == HealthConnectAvailability.AVAILABLE) client.permissionController.revokeAllPermissions()
    }

    private companion object {
        /** Health Connect's maximum. A month of anybody's workouts or weigh-ins fits in one page. */
        const val PAGE_SIZE = 5_000

        /**
         * The most body records one insert or delete carries. Well under [PAGE_SIZE], because a
         * write travels as one binder transaction with every record in it, and a transaction
         * that outgrows its buffer fails whole.
         */
        const val MAX_RECORDS_PER_CALL = 1_000

        val HealthConnectBodyMetric.recordType: KClass<out Record>
            get() = when (this) {
                HealthConnectBodyMetric.WEIGHT -> WeightRecord::class
                HealthConnectBodyMetric.BODY_FAT -> BodyFatRecord::class
            }

        val HealthConnectSetMetric.recordType: KClass<out Record>
            get() = when (this) {
                HealthConnectSetMetric.DISTANCE -> DistanceRecord::class
                HealthConnectSetMetric.ELEVATION_GAINED -> ElevationGainedRecord::class
                HealthConnectSetMetric.STEPS -> StepsRecord::class
            }
    }
}
