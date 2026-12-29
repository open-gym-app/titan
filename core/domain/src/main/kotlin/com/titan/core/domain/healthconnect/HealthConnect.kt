package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.validation.SetValidator

/** Android's Health Connect, as far as Titan uses it. Every operation reads [grantedAccess] when it runs. */
interface HealthConnect {

    /** Whether Health Connect can be used on this device at all. */
    fun availability(): HealthConnectAvailability

    /** Whether Health Connect here stores a segment's weight, set index and effort. */
    fun supportsSets(): Boolean

    /** The platform permission names this integration asks for, as one set. */
    val permissions: Set<String>

    /** The permissions this app holds right now. Empty when Health Connect is not available. */
    suspend fun grantedAccess(): Set<HealthConnectAccess>

    /**
     * Writes, or rewrites, the record for one Titan session.
     *
     * @throws Exception whatever the provider throws.
     */
    suspend fun writeSession(
        sessionId: Long,
        version: Long,
        session: HealthConnectSession,
    )

    /**
     * Removes the record [writeSession] wrote for this session, if there is one.
     *
     * @param startedAt the session's start, the other half of the record's key.
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteSession(
        sessionId: Long,
        startedAt: Long,
    )

    /**
     * Writes, or rewrites, the `TotalCaloriesBurnedRecord` of one Titan session, over the same span as its session
     * record.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun writeCalories(
        sessionId: Long,
        version: Long,
        calories: HealthConnectCalories,
    )

    /**
     * Removes the record [writeCalories] wrote for this session, if there is one.
     *
     * @param startedAt the session's start, the other half of the record's key.
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteCalories(
        sessionId: Long,
        startedAt: Long,
    )

    /**
     * Writes, or rewrites, the records of one session's cardio sets: a `DistanceRecord`, an `ElevationGainedRecord` or
     * a `StepsRecord` per [HealthConnectSetFigure], each over its own set's span.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun writeSetFigures(
        sessionId: Long,
        sessionStartedAt: Long,
        version: Long,
        figures: List<HealthConnectSetFigure>,
    )

    /**
     * The set ids of every [metric] record this app wrote for the session [sessionId] that started at
     * [sessionStartedAt].
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readSetFigureIds(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): Set<Long>

    /**
     * Removes the [metric] records [writeSetFigures] wrote for [setIds] of this session, by the key it wrote them
     * under.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteSetFigures(
        metric: HealthConnectSetMetric,
        sessionId: Long,
        sessionStartedAt: Long,
        setIds: Set<Long>,
    )

    /**
     * Every `TotalCaloriesBurnedRecord` that overlaps `[from, until)`, from every app, this one included.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord>

    /**
     * The average and the highest heart rate recorded over `[from, until)`, by every app together, or null when nothing
     * was recorded there.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readHeartRate(
        from: Long,
        until: Long,
    ): HealthConnectHeartRate?

    /**
     * Every exercise session record that starts in `[startedFrom, startedUntil)`, from every app, this one included —
     * telling them apart is [HealthConnectRecord.writtenByThisApp]'s job.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readSessions(
        startedFrom: Long,
        startedUntil: Long,
    ): List<HealthConnectRecord>

    /**
     * Writes, or rewrites, figures of Titan body measurements.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>)

    /**
     * Removes the records [writeBodyReadings] wrote for these figures of these measurements, where there are any, in as
     * few calls as [writeBodyReadings] makes.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>)

    /**
     * Every [metric] record measured in `[measuredFrom, measuredUntil)`, from every app, this one included — as
     * [readSessions], [HealthConnectBodyRecord.writtenByThisApp] tells them apart.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readBodyReadings(
        metric: HealthConnectBodyMetric,
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<HealthConnectBodyRecord>

    /** Whether [revokeAccess] takes effect at once. */
    val canRevokeAccess: Boolean

    /**
     * Gives back everything this app was granted.
     *
     * @throws IllegalStateException when [canRevokeAccess] is false.
     */
    suspend fun revokeAccess()
}

/** The three answers Health Connect's own status check gives, in the app's words. */
enum class HealthConnectAvailability {

    /** Installed, up to date, and usable. */
    AVAILABLE,

    /** The device could run Health Connect, but the provider is missing or too old. */
    NOT_INSTALLED,

    /** Never on this device: below Android 9, or a build Health Connect does not support. */
    UNSUPPORTED,
}

/** The permission set, one value per platform permission, as the domain reasons about them. */
enum class HealthConnectAccess {

    /** Read exercise sessions — what [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] needs. */
    READ_EXERCISE,

    /**
     * Write exercise sessions — what [com.titan.core.domain.usecase.SyncToHealthConnectUseCase] needs, and what
     * [com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase] needs to take one back out: Health Connect
     * asks for the write permission to delete.
     */
    WRITE_EXERCISE,

    /** Read body weight — half of what [com.titan.core.domain.usecase.ImportBodyFromHealthConnectUseCase] can use. */
    READ_WEIGHT,

    /** Write body weight — half of what [com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase] can use. */
    WRITE_WEIGHT,

    /** Read body fat — the other half of what the body import can use. */
    READ_BODY_FAT,

    /** Write body fat — the other half of what the body sync can use. */
    WRITE_BODY_FAT,

    /** Write total calories burned. */
    WRITE_TOTAL_CALORIES_BURNED,

    /** Read total calories burned. */
    READ_TOTAL_CALORIES_BURNED,

    /**
     * Write distance — what [com.titan.core.domain.usecase.SyncToHealthConnectUseCase] needs to send the distance of a
     * workout's cardio sets beside it, one record per set over the time the set took.
     */
    WRITE_DISTANCE,

    /** Write elevation gained — [WRITE_DISTANCE], for the climb of a cardio set. */
    WRITE_ELEVATION_GAINED,

    /** Write steps — [WRITE_DISTANCE], for the steps of a cardio set. */
    WRITE_STEPS,

    /**
     * Read heart rate — what [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase] and
     * [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] need to keep a workout's average and highest heart
     * rate, from what a watch recorded while it ran.
     */
    READ_HEART_RATE,
}

/**
 * The two figures of a [com.titan.core.domain.model.BodyMeasurement] that Health Connect has a record type for:
 * `WeightRecord` and `BodyFatRecord`.
 */
enum class HealthConnectBodyMetric {

    /** Body weight, in milligrams, as [com.titan.core.domain.model.BodyMeasurement.weight]. */
    WEIGHT,

    /** Body fat, in tenths of a percent, as [com.titan.core.domain.model.BodyMeasurement.bodyFat]. */
    BODY_FAT,
    ;

    /** The permission that reads this figure. */
    val readAccess: HealthConnectAccess
        get() = when (this) {
            WEIGHT -> HealthConnectAccess.READ_WEIGHT
            BODY_FAT -> HealthConnectAccess.READ_BODY_FAT
        }

    /** The permission that writes this figure. */
    val writeAccess: HealthConnectAccess
        get() = when (this) {
            WEIGHT -> HealthConnectAccess.WRITE_WEIGHT
            BODY_FAT -> HealthConnectAccess.WRITE_BODY_FAT
        }
}

/**
 * The three figures of a cardio [com.titan.core.domain.model.WorkoutSet] that Health Connect has an interval record
 * type for: `DistanceRecord`, `ElevationGainedRecord` and `StepsRecord`.
 */
enum class HealthConnectSetMetric {

    /** The set's distance, in centimetres, as [com.titan.core.domain.model.WorkoutSet.distance]. */
    DISTANCE,

    /** The set's climb, in centimetres, as [com.titan.core.domain.model.WorkoutSet.elevationGain]. */
    ELEVATION_GAINED,

    /** The set's steps, a count, as [com.titan.core.domain.model.WorkoutSet.steps]. */
    STEPS,
    ;

    /** The permission that writes this figure — and, in Health Connect, deletes and reads back Titan's own. */
    val writeAccess: HealthConnectAccess
        get() = when (this) {
            DISTANCE -> HealthConnectAccess.WRITE_DISTANCE
            ELEVATION_GAINED -> HealthConnectAccess.WRITE_ELEVATION_GAINED
            STEPS -> HealthConnectAccess.WRITE_STEPS
        }

    /** The figures Health Connect accepts, in this figure's stored unit. */
    val writable: LongRange
        get() = when (this) {
            DISTANCE -> 1L..MAX_LENGTH_CM
            ELEVATION_GAINED -> 1L..minOf(MAX_LENGTH_CM, SetValidator.ELEVATION_GAIN_MAX_CM)
            STEPS -> 1L..MAX_STEPS
        }

    private companion object {
        /** `DistanceRecord`'s and `ElevationGainedRecord`'s ceiling, 1,000 km, in centimetres. */
        const val MAX_LENGTH_CM = 100_000_000L

        /** `StepsRecord`'s ceiling. */
        const val MAX_STEPS = 1_000_000L
    }
}

/**
 * One figure of one cardio set, in the shape of a Health Connect interval record: the set, which figure, the span the
 * set took and the value.
 *
 * @property setId the set's id, half of the record's key.
 * @property startedAt epoch milliseconds, inside the session's span.
 * @property endedAt epoch milliseconds, strictly after [startedAt].
 * @property value in [metric]'s stored unit: centimetres for a distance or a climb, a count for steps.
 */
data class HealthConnectSetFigure(
    val setId: Long,
    val metric: HealthConnectSetMetric,
    val startedAt: Long,
    val endedAt: Long,
    val value: Long,
) {
    init {
        require(endedAt > startedAt) { "a span must end after it starts, was $startedAt..$endedAt" }
        require(value in metric.writable) { "$metric $value is outside what Health Connect accepts" }
    }
}

/**
 * One figure at one instant, in the shape Health Connect holds it: a weight or a body fat, and when it was measured.
 *
 * @property measuredAt epoch milliseconds.
 * @property value in the figure's canonical unit: milligrams for [HealthConnectBodyMetric.WEIGHT], tenths of a percent
 *   for [HealthConnectBodyMetric.BODY_FAT].
 */
data class HealthConnectBodyReading(
    val metric: HealthConnectBodyMetric,
    val measuredAt: Long,
    val value: Long,
)

/**
 * One figure of one Titan body measurement to write: [HealthConnect.writeBodyReadings]'s unit.
 *
 * @property version at least the measurement's `updated_at`, and above every version written before.
 */
data class HealthConnectBodyWrite(
    val measurementId: Long,
    val version: Long,
    val reading: HealthConnectBodyReading,
)

/**
 * One figure of one Titan body measurement to remove: [HealthConnect.deleteBodyReadings]'s unit, keyed as the write
 * was.
 *
 * @property measuredAt the measurement's `created_at`, epoch milliseconds.
 */
data class HealthConnectBodyRemoval(
    val measurementId: Long,
    val measuredAt: Long,
    val metric: HealthConnectBodyMetric,
)

/**
 * A body reading read back from Health Connect.
 *
 * @property id Health Connect's own id for the record.
 * @property writtenByThisApp whether Titan wrote it.
 */
data class HealthConnectBodyRecord(
    val id: String,
    val reading: HealthConnectBodyReading,
    val writtenByThisApp: Boolean,
)

/**
 * A body record an earlier import dealt with, as the import remembers it: which record, and which figure at which
 * instant it held.
 *
 * @property id Health Connect's own id for the record.
 * @property measuredAt epoch milliseconds.
 */
data class HealthConnectImportedBodyRecord(
    val id: String,
    val measuredAt: Long,
    val metric: HealthConnectBodyMetric,
)

/**
 * One exercise session, in the shape it has in Health Connect: a span, a type, two pieces of text and a segment per
 * set.
 *
 * @property startedAt epoch milliseconds.
 * @property endedAt epoch milliseconds, strictly after [startedAt]: Health Connect refuses a session that ends where it
 *   starts.
 */
data class HealthConnectSession(
    val startedAt: Long,
    val endedAt: Long,
    val activity: WorkoutActivity,
    val title: String? = null,
    val notes: String? = null,
    val segments: List<HealthConnectSegment> = emptyList(),
) {
    init {
        require(endedAt > startedAt) { "a session must end after it starts, was $startedAt..$endedAt" }
    }

    companion object {

        /** The shortest span a session's records are written over: a second. */
        const val MIN_DURATION_MILLIS: Long = 1_000L

        /**
         * Where the records of a session that started at [startedAt] and finished at [finishedAt] end: the finish, held
         * [MIN_DURATION_MILLIS] after the start.
         */
        fun endOf(
            startedAt: Long,
            finishedAt: Long,
        ): Long = finishedAt.coerceAtLeast(startedAt + MIN_DURATION_MILLIS)
    }
}

/**
 * What one workout burned, in the shape of a `TotalCaloriesBurnedRecord`: a span and an energy.
 *
 * @property startedAt epoch milliseconds, the start of the session record it goes with.
 * @property endedAt epoch milliseconds, the end of that record, strictly after [startedAt].
 * @property kilocalories the figure, in [com.titan.core.domain.model.WorkoutSession.calories]'s unit.
 * @property source where the figure came from.
 */
data class HealthConnectCalories(
    val startedAt: Long,
    val endedAt: Long,
    val kilocalories: Int,
    val source: CalorieSource?,
) {
    init {
        require(endedAt > startedAt) { "a span must end after it starts, was $startedAt..$endedAt" }
        require(kilocalories > 0) { "nothing to write: $kilocalories kcal" }
    }
}

/**
 * A `TotalCaloriesBurnedRecord` read back from Health Connect, whoever wrote it.
 *
 * @property startedAt epoch milliseconds.
 * @property endedAt epoch milliseconds, strictly after [startedAt], as Health Connect holds every interval record to.
 * @property kilocalories the energy, as Health Connect hands it over: a fraction, since another app's figure is rarely
 *   a whole number.
 * @property origin the package name of the app that wrote it.
 * @property writtenByThisApp whether Titan wrote it.
 */
data class HealthConnectCaloriesRecord(
    val startedAt: Long,
    val endedAt: Long,
    val kilocalories: Double,
    val origin: String,
    val writtenByThisApp: Boolean,
) {
    init {
        require(endedAt > startedAt) { "a span must end after it starts, was $startedAt..$endedAt" }
    }
}

/**
 * Health Connect's aggregate of `HeartRateRecord`s over one span, as it hands it over: whole beats per minute,
 * unchecked.
 *
 * @property averageBpm the average over every sample in the span.
 * @property maxBpm the highest sample in the span.
 */
data class HealthConnectHeartRate(
    val averageBpm: Long,
    val maxBpm: Long,
) {

    /** The figures as a session stores them, or null when they cannot be a heart rate. */
    val forSession: SessionHeartRate? get() = SessionHeartRate.of(averageBpm = averageBpm, maxBpm = maxBpm)
}

/**
 * A session read back from Health Connect.
 *
 * @property id Health Connect's own id for the record, unique across every app that writes there.
 * @property origin the package name of the app that wrote it, opaque as [HealthConnectCaloriesRecord.origin] is:
 *   compared with a calories record's.
 * @property writtenByThisApp whether Titan is the app that wrote it.
 */
data class HealthConnectRecord(
    val id: String,
    val session: HealthConnectSession,
    val origin: String,
    val writtenByThisApp: Boolean,
)

/** [HealthConnect.availability], with a status check that throws read as "not on this phone". */
fun HealthConnect.availabilityOrUnsupported(): HealthConnectAvailability =
    try {
        availability()
    } catch (_: RuntimeException) {
        HealthConnectAvailability.UNSUPPORTED
    }
