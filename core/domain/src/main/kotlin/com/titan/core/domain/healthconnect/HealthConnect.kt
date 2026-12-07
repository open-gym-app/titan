package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.validation.SetValidator

/**
 * Android's Health Connect, as far as Titan uses it: exercise sessions, body weight and body fat,
 * each written and read, the total calories a workout burned, written beside its session and
 * read back from the other apps that measured it, the distance, elevation gained and steps of each
 * cardio set, written beside its session, and the heart rate other apps recorded during a workout,
 * read only.
 *
 * An interface here and an implementation in `:core:data` for the reason every platform service
 * in the domain is one (compare [com.titan.core.domain.notification.NotificationPermission]):
 * the rules about *when* to write and *what* counts as a duplicate are business logic and are
 * tested on the JVM, while the client that talks to the Health Connect provider is IPC that only
 * a device can answer.
 *
 * ### There is no "sync on" switch besides the permission
 *
 * Whether finished sessions are written is whether [HealthConnectAccess.WRITE_EXERCISE] is
 * granted, and nothing else — and the same holds for a weight or a body fat and its own
 * permission, and for a workout's calories, and a cardio set's distance, elevation and steps, each
 * with its own permission together with the session's, since a figure is only written with its
 * workout. A preference beside it would be a second answer to the same
 * question, and the two disagree the moment the user revokes access in Health Connect's own
 * settings — which they can, at any time, without this app hearing about it. So every operation
 * asks [grantedAccess] at the moment it runs, and disconnecting is [revokeAccess] — or, where
 * [canRevokeAccess] is false, turning the permissions off in Health Connect.
 *
 * The one setting beside the permissions is whether the sets go inside the session record
 * ([HealthConnectSetsConsent]). It answers a question no permission does: the sets travel under
 * [HealthConnectAccess.WRITE_EXERCISE], which a user may have granted when Titan did not send
 * them, so it narrows what that grant writes and never stands in for it.
 */
interface HealthConnect {

    /** Whether Health Connect can be used on this device at all. Cheap, and asked every time. */
    fun availability(): HealthConnectAvailability

    /**
     * Whether Health Connect here stores a segment's weight, set index and effort. Only a session
     * written where it does carries segments: without those fields a segment would be a rep count
     * with no load, so such a phone gets the session record alone. False when Health Connect is not
     * available.
     */
    fun supportsSets(): Boolean

    /**
     * The platform permission names this integration asks for, as one set.
     *
     * Opaque strings to the domain: they exist so the screen can hand them to the system's
     * permission dialog, which is the one place they are needed and the one module that may not
     * see the Health Connect client. Every name here maps to one [HealthConnectAccess].
     */
    val permissions: Set<String>

    /** Which of the twelve this app holds right now. Empty when Health Connect is not available. */
    suspend fun grantedAccess(): Set<HealthConnectAccess>

    /**
     * Writes, or rewrites, the record for one Titan session.
     *
     * Keyed by [sessionId] together with the session's start, so a second write for the same
     * session replaces the first rather than adding a copy: Health Connect upserts by the client
     * record id, and keeps whichever write carries the higher [version]. A version that grows
     * with every write — the sync passes the time of the write, raised by [HealthConnectVersions]
     * above every version written before — is what makes a retry harmless and the latest write
     * win. The start is part of the key because an id can be
     * given out again — after "delete all data", or a restore over a reinstall — and a new
     * workout under an old number must not replace the record of the one that had it.
     *
     * @throws Exception whatever the provider throws — a revoked permission, a quota, a provider
     *   that went away. Callers decide whether that is worth reporting.
     */
    suspend fun writeSession(
        sessionId: Long,
        version: Long,
        session: HealthConnectSession,
    )

    /**
     * Removes the record [writeSession] wrote for this session, if there is one — a session the
     * user deleted from the history. An id with nothing behind it is no error, and deletes
     * nothing.
     *
     * By the same key [writeSession] writes under, which only ever names a record this app wrote:
     * Health Connect lets an app delete its own records and no one else's, and a session imported
     * from another app is never asked about here.
     *
     * The calories record is not part of it, nor are the records of its sets. Whether the
     * provider removes them with the session is not something its documentation promises, so a
     * caller deleting a session deletes its calories itself, with [deleteCalories], and its sets'
     * figures with [readSetFigureIds] and [deleteSetFigures].
     *
     * @param startedAt the session's start, the other half of the record's key. The caller
     *   passes it because the session's row is gone by the time this runs.
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteSession(
        sessionId: Long,
        startedAt: Long,
    )

    /**
     * Writes, or rewrites, the `TotalCaloriesBurnedRecord` of one Titan session, over the same
     * span as its session record.
     *
     * Keyed by [sessionId] and the session's start, as [writeSession] is and for its reason, under
     * an id of its own: a rewrite with a higher [version] replaces the record rather than adding a
     * second figure for one workout, which other apps would sum into the day's total.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun writeCalories(
        sessionId: Long,
        version: Long,
        calories: HealthConnectCalories,
    )

    /**
     * Removes the record [writeCalories] wrote for this session, if there is one — a figure the
     * user cleared, or a session they deleted. An id with nothing behind it is no error, and
     * deletes nothing.
     *
     * @param startedAt the session's start, the other half of the record's key.
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteCalories(
        sessionId: Long,
        startedAt: Long,
    )

    /**
     * Writes, or rewrites, the records of one session's cardio sets: a `DistanceRecord`, an
     * `ElevationGainedRecord` or a `StepsRecord` per [HealthConnectSetFigure], each over its own
     * set's span.
     *
     * Each is keyed by the session — [sessionId] and [sessionStartedAt], for [writeSession]'s
     * reason — and by its set's id, under a prefix of its own per [HealthConnectSetMetric]: a
     * rewrite with a higher [version] replaces a set's record rather than adding a second figure
     * for the same minutes, which would count the distance twice in the day's total. The session
     * half of the key is what lets [readSetFigureIds] find a session's records again without
     * anything stored on this side.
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
     * The set ids of every [metric] record this app wrote for the session [sessionId] that started
     * at [sessionStartedAt] — the records [writeSetFigures] made, as Health Connect holds them now.
     *
     * Read back from Health Connect over the session's span, `[sessionStartedAt, sessionEndedAt)`,
     * which every set's record lies inside, and only from this app's own records: Health Connect
     * lets an app that may write a type read what it wrote of it, in the background too, without
     * the read permission, as long as the read names nothing but the app itself. The client record
     * id says which session and which set a record is; a record of another session that shares the
     * span is left out by it.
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
     * Removes the [metric] records [writeSetFigures] wrote for [setIds] of this session, by the key
     * it wrote them under. An id with nothing behind it is no error, and deletes nothing.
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
     * Every `TotalCaloriesBurnedRecord` that overlaps `[from, until)`, from every app, this one
     * included — as [readSessions], [HealthConnectCaloriesRecord.writtenByThisApp] tells them
     * apart, and [MeasuredCalories] decides what the ones from other apps add up to.
     *
     * Overlapping rather than starting inside, because another app's figure for a workout need
     * not start when Titan's session did: a watch started a minute late, or an app that records
     * the whole day in slices, has records that begin before the session and still describe it.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readCalories(
        from: Long,
        until: Long,
    ): List<HealthConnectCaloriesRecord>

    /**
     * The average and the highest heart rate recorded over `[from, until)`, by every app together,
     * or **null** when nothing was recorded there.
     *
     * Health Connect's aggregate over `HeartRateRecord`s rather than the samples themselves: a
     * watch writes a sample every few seconds, and an hour's workout is a thousand of them to page
     * through for two numbers the provider works out where they are stored. Unlike the calories
     * ([MeasuredCalories]), the aggregate is safe to take as it is. It has no record of this app's
     * to leave out — Titan writes no heart rate — and two apps measuring one workout do not add up
     * to a wrong figure: an average over both sets of samples, and the higher of their highest, are
     * still a heart rate the user's heart reached.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readHeartRate(
        from: Long,
        until: Long,
    ): HealthConnectHeartRate?

    /**
     * Every exercise session record that starts in `[startedFrom, startedUntil)`, from every app,
     * this one included — telling them apart is [HealthConnectRecord.writtenByThisApp]'s job.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readSessions(
        startedFrom: Long,
        startedUntil: Long,
    ): List<HealthConnectRecord>

    /**
     * Writes, or rewrites, figures of Titan body measurements — one per [writes], in as few calls
     * to the provider as their number allows.
     *
     * Each is keyed by its [HealthConnectBodyWrite.measurementId] together with the reading's
     * [HealthConnectBodyReading.measuredAt], for [writeSession]'s reason: an id can be given out
     * again, and the time a measurement was taken is fixed for the life of its row — the form
     * shows it and does not edit it. Health Connect keeps the write with the higher
     * [HealthConnectBodyWrite.version], so an edit, which carries a higher one, replaces the record
     * rather than adding a copy.
     *
     * Many at once because Health Connect limits how often an app may call it from the
     * background, and a file import can hand over years of weigh-ins: one call each would spend
     * that allowance long before the last of them.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does. Readings already
     *   written by then stay written, and writing them again is harmless.
     */
    suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>)

    /**
     * Removes the records [writeBodyReadings] wrote for these figures of these measurements,
     * where there are any, in as few calls as [writeBodyReadings] makes. Nothing else: Health
     * Connect lets an app delete only what it wrote itself.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>)

    /**
     * Every [metric] record measured in `[measuredFrom, measuredUntil)`, from every app, this one
     * included — as [readSessions], [HealthConnectBodyRecord.writtenByThisApp] tells them apart.
     *
     * @throws Exception whatever the provider throws, as [writeSession] does.
     */
    suspend fun readBodyReadings(
        metric: HealthConnectBodyMetric,
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<HealthConnectBodyRecord>

    /**
     * Whether [revokeAccess] takes effect at once, and so whether this app can disconnect itself.
     *
     * False from Android 14, where giving permissions back only takes effect when the process
     * dies: until then every read of the grant still says it is held, and the sync keeps writing.
     * A "Disconnect" that changes nothing on screen is worse than none, so there the user turns
     * access off in Health Connect's own permission page instead.
     */
    val canRevokeAccess: Boolean

    /**
     * Gives back everything this app was granted. Records already written stay where they are.
     *
     * @throws IllegalStateException when [canRevokeAccess] is false.
     */
    suspend fun revokeAccess()
}

/** The three answers Health Connect's own status check gives, in the app's words. */
enum class HealthConnectAvailability {

    /** Installed, up to date, and usable. */
    AVAILABLE,

    /**
     * The device could run Health Connect, but the provider is missing or too old. Android 9 to
     * 13, where Health Connect is an app from the Play Store rather than part of the system.
     */
    NOT_INSTALLED,

    /** Never on this device: below Android 9, or a build Health Connect does not support. */
    UNSUPPORTED,
}

/**
 * The permission set, one value per platform permission, as the domain reasons about them.
 *
 * One per permission rather than a read and a write for everything, because Health Connect's
 * dialog lists each data type on its own switch: a user can share their workouts and keep their
 * weight to themselves, and every operation has to ask about the one type it touches.
 */
enum class HealthConnectAccess {

    /** Read exercise sessions — what [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] needs. */
    READ_EXERCISE,

    /**
     * Write exercise sessions — what [com.titan.core.domain.usecase.SyncToHealthConnectUseCase]
     * needs, and what [com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase] needs
     * to take one back out: Health Connect asks for the write permission to delete.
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

    /**
     * Write total calories burned — what [com.titan.core.domain.usecase.SyncToHealthConnectUseCase]
     * needs to send a workout's calories beside it. Its own switch, so it can be refused while the
     * workouts themselves are shared; on its own it writes nothing, since a figure is only ever
     * written with the session it belongs to.
     *
     * Total and not active calories, because the figure Titan holds is gross: the estimate counts
     * what the body would have burned at rest over the same time, and a figure the user typed can
     * be either. Writing it as active would overstate the workout.
     */
    WRITE_TOTAL_CALORIES_BURNED,

    /**
     * Read total calories burned — what [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase]
     * and [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] need to take a workout's
     * calories from the app that measured it, a watch most often.
     *
     * Total, the record Titan writes, and only total: a figure read here takes the place of the
     * estimate in one column, and the estimate is gross. `ActiveCaloriesBurnedRecord` leaves out
     * what the body burns at rest, so an active figure stored there would read as a workout that
     * burned less than the estimate said, and turning it into a total would mean adding a resting
     * rate Titan can only guess at. Nor are the two ever added together: an app that writes both
     * counts its active calories inside its total.
     */
    READ_TOTAL_CALORIES_BURNED,

    /**
     * Write distance — what [com.titan.core.domain.usecase.SyncToHealthConnectUseCase] needs to send
     * the distance of a workout's cardio sets beside it, one record per set over the time the set
     * took. Its own switch, as each set figure has; on its own it writes nothing, since a figure is
     * only ever written with the session it belongs to.
     */
    WRITE_DISTANCE,

    /** Write elevation gained — [WRITE_DISTANCE], for the climb of a cardio set. */
    WRITE_ELEVATION_GAINED,

    /**
     * Write steps — [WRITE_DISTANCE], for the steps of a cardio set.
     *
     * Health Connect's daily total does not count these on top of the phone's or a watch's step
     * counter: its aggregate keeps one app's figure wherever two apps' records cover the same
     * minutes. See [com.titan.core.domain.usecase.SyncToHealthConnectUseCase], "Steps".
     */
    WRITE_STEPS,

    /**
     * Read heart rate — what [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase]
     * and [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] need to keep a workout's
     * average and highest heart rate, from what a watch recorded while it ran.
     *
     * Read only. Titan measures no heart rate, so it has none to write, and asks for no write
     * permission it would never use. Its own switch, as every type is: refused, every workout keeps
     * everything else it has, and simply shows no heart rate.
     */
    READ_HEART_RATE,
}

/**
 * The two figures of a [com.titan.core.domain.model.BodyMeasurement] that Health Connect has a
 * record type for: `WeightRecord` and `BodyFatRecord`. The circumferences have none, and stay on
 * this phone.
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
 * The three figures of a cardio [com.titan.core.domain.model.WorkoutSet] that Health Connect has an
 * interval record type for: `DistanceRecord`, `ElevationGainedRecord` and `StepsRecord`.
 *
 * Persisted nowhere: Health Connect holds them by a client record id built from the constant's
 * meaning, not its name, so a rename here is free.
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

    /**
     * The figures Health Connect accepts, in this figure's stored unit. Below the floor is no
     * figure — a zero distance says nothing a record should — and above the ceiling is one the
     * client refuses to build: 1,000 km of distance, 1,000 km of climb, a million steps. Titan's own
     * bounds ([SetValidator]) reach further for distance and steps, so a set past Health Connect's
     * keeps its figure in the history and writes none.
     */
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
 * One figure of one cardio set, in the shape of a Health Connect interval record: the set, which
 * figure, the span the set took and the value.
 *
 * @property setId the set's id, half of the record's key.
 * @property startedAt epoch milliseconds, inside the session's span.
 * @property endedAt epoch milliseconds, strictly after [startedAt], for [HealthConnectSession]'s
 *   reason, and inside the session's span.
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
 * One figure at one instant, in the shape Health Connect holds it: a weight or a body fat, and
 * when it was measured.
 *
 * @property measuredAt epoch milliseconds.
 * @property value in the figure's canonical unit: milligrams for [HealthConnectBodyMetric.WEIGHT],
 *   tenths of a percent for [HealthConnectBodyMetric.BODY_FAT].
 */
data class HealthConnectBodyReading(
    val metric: HealthConnectBodyMetric,
    val measuredAt: Long,
    val value: Long,
)

/**
 * One figure of one Titan body measurement to write: [HealthConnect.writeBodyReadings]'s unit.
 *
 * @property version at least the measurement's `updated_at`, and above every version written
 *   before (see [HealthConnectVersions]) — the later write wins.
 */
data class HealthConnectBodyWrite(
    val measurementId: Long,
    val version: Long,
    val reading: HealthConnectBodyReading,
)

/**
 * One figure of one Titan body measurement to remove: [HealthConnect.deleteBodyReadings]'s unit,
 * keyed as the write was.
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
 * @property writtenByThisApp whether Titan wrote it — a copy of a measurement already in the
 *   local history, and never something to import.
 */
data class HealthConnectBodyRecord(
    val id: String,
    val reading: HealthConnectBodyReading,
    val writtenByThisApp: Boolean,
)

/**
 * A body record an earlier import dealt with, as the import remembers it: which record, and which
 * figure at which instant it held. Not its value — whatever the user has since done with that
 * figure is theirs, and the import only needs to know it has been offered.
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
 * One exercise session, in the shape it has in Health Connect: a span, a type, two pieces of text
 * and a segment per set.
 *
 * @property startedAt epoch milliseconds.
 * @property endedAt epoch milliseconds, strictly after [startedAt]: Health Connect refuses a
 *   session that ends where it starts.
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

        /**
         * The shortest span a session's records are written over: a second.
         *
         * Health Connect refuses a session that ends where it starts, and a backwards clock
         * adjustment mid-workout can leave a finish stamped before its start —
         * `FinishSessionUseCase` clamps the duration it reports for the same reason. The workout
         * happened; a second-long record of it is closer to the truth than no record at all.
         */
        const val MIN_DURATION_MILLIS: Long = 1_000L

        /**
         * Where the records of a session that started at [startedAt] and finished at [finishedAt]
         * end: the finish, held [MIN_DURATION_MILLIS] after the start. The sync writes up to here
         * and a delete reads back up to here, so the two agree on the span a session's records lie
         * in.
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
 * @property endedAt epoch milliseconds, the end of that record, strictly after [startedAt] for
 *   [HealthConnectSession]'s reason.
 * @property kilocalories the figure, in [com.titan.core.domain.model.WorkoutSession.calories]'s
 *   unit.
 * @property source where the figure came from, so a figure the user typed can be written as one
 *   and an estimate is not passed off as entered. Null when unknown.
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
 * @property endedAt epoch milliseconds, strictly after [startedAt], as Health Connect holds every
 *   interval record to.
 * @property kilocalories the energy, as Health Connect hands it over: a fraction, since another
 *   app's figure is rarely a whole number. [MeasuredCalories] works with it as it is and rounds
 *   once, to the whole kilocalories [com.titan.core.domain.model.WorkoutSession.calories] stores.
 * @property origin the package name of the app that wrote it — opaque to the domain, and only
 *   compared, so that two apps' figures for one workout are told apart rather than added up.
 * @property writtenByThisApp whether Titan wrote it — a copy of a figure already on a session, and
 *   never a measurement to read back.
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
 * Health Connect's aggregate of `HeartRateRecord`s over one span, as it hands it over: whole beats
 * per minute, unchecked.
 *
 * @property averageBpm the average over every sample in the span.
 * @property maxBpm the highest sample in the span.
 */
data class HealthConnectHeartRate(
    val averageBpm: Long,
    val maxBpm: Long,
) {

    /**
     * The figures as a session stores them, or null when they cannot be a heart rate — see
     * [SessionHeartRate.of]. Another app's record is not something Titan vouches for, so it is
     * held to the same bounds a backup is.
     */
    val forSession: SessionHeartRate? get() = SessionHeartRate.of(averageBpm = averageBpm, maxBpm = maxBpm)
}

/**
 * A session read back from Health Connect.
 *
 * @property id Health Connect's own id for the record, unique across every app that writes there.
 * @property origin the package name of the app that wrote it, opaque as
 *   [HealthConnectCaloriesRecord.origin] is: compared with a calories record's, so a session
 *   imported from here takes the calories of the app that recorded it ([MeasuredCalories]).
 * @property writtenByThisApp whether Titan is the app that wrote it — which makes it a copy of a
 *   session already in the local history, and never something to import.
 */
data class HealthConnectRecord(
    val id: String,
    val session: HealthConnectSession,
    val origin: String,
    val writtenByThisApp: Boolean,
)

/**
 * [HealthConnect.availability], with a status check that throws read as "not on this phone".
 *
 * The check asks the package manager, which can throw; the use cases catch that into their
 * `Result`, and a screen that crashed on it instead would be the one place it surfaced. Every
 * screen that hides a row where Health Connect is missing asks through this.
 */
fun HealthConnect.availabilityOrUnsupported(): HealthConnectAvailability =
    try {
        availability()
    } catch (_: RuntimeException) {
        HealthConnectAvailability.UNSUPPORTED
    }
