package com.titan.core.domain.repository

import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.model.BodyMeasurement
import kotlinx.coroutines.flow.Flow

/** The body measurement history — what #M5-15's body screen plots, lists and edits. */
interface BodyMeasurementRepository {

    /** Every entry, newest first, re-emitted as the history changes. */
    fun getAll(): Flow<List<BodyMeasurement>>

    /** The most recent entry, or null when nothing has been logged. */
    fun getLatest(): Flow<BodyMeasurement?>

    /** The entry with [id], or null when there is none. */
    suspend fun get(id: Long): BodyMeasurement?

    /**
     * Every entry measured in `[measuredFrom, measuredUntil)`, oldest first — the local side of the Health Connect
     * import's duplicate check, which compares by when a figure was taken.
     */
    suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurement>

    /**
     * How many entries measured from [measuredFrom] on sharing past data with Health Connect could send: every one with
     * a weight or a body fat, the two figures Health Connect has a record for, that was not imported from Health
     * Connect in the first place.
     */
    suspend fun countToShare(measuredFrom: Long): MeasurementsToShare

    /**
     * The next [limit] of the entries [countToShare] counts that hold a figure asked for — a weight where [withWeight],
     * a body fat where [withBodyFat] — newest first, starting after the position `(beforeMeasuredAt, beforeId)`;
     * `Long.MAX_VALUE` for both is the beginning.
     */
    suspend fun getToShare(
        measuredFrom: Long,
        withWeight: Boolean,
        withBodyFat: Boolean,
        beforeMeasuredAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<BodyMeasurement>

    /** Stores a new entry and returns its id. */
    suspend fun insert(measurement: BodyMeasurement): Long

    /** The Health Connect records an earlier import dealt with, among those measured from [measuredFrom] on. */
    suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord>

    /**
     * Stores what one Health Connect import did, in one transaction: [added] as new entries, [completed] over the
     * earlier imported entries they replace, and every one of [records] as dealt with.
     */
    suspend fun saveHealthConnectImport(
        added: List<BodyMeasurement>,
        completed: List<BodyMeasurement>,
        records: List<HealthConnectBodyRecord>,
        forgetBefore: Long,
    )

    /** Overwrites the entry with [BodyMeasurement.id], in full. */
    suspend fun update(measurement: BodyMeasurement)

    /** Removes the entry, or does nothing when no row has that id. */
    suspend fun delete(id: Long)
}

/**
 * How many past entries sharing them with Health Connect could send, as [BodyMeasurementRepository.countToShare] counts
 * them.
 *
 * @property withWeight the entries holding a weight.
 * @property withBodyFat the entries holding a body fat.
 * @property withEither the entries holding one or both: fewer than the two above added up by the entries holding both,
 *   which are one row to send.
 */
data class MeasurementsToShare(
    val withWeight: Int,
    val withBodyFat: Int,
    val withEither: Int,
)
