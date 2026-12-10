package com.titan.core.domain.repository

import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.model.BodyMeasurement
import kotlinx.coroutines.flow.Flow

/**
 * The body measurement history — what #M5-15's body screen plots, lists and edits.
 *
 * Timestamps are the caller's, as everywhere else in the data layer: [BodyMeasurement.createdAt]
 * is when the measurement was *taken* and is what both queries order by, so an entry logged
 * this evening for this morning's weigh-in sits where it belongs in the series rather than
 * where it was typed. Nothing here stamps a clock of its own.
 *
 * Validation is the caller's too — see
 * [com.titan.core.domain.validation.BodyMeasurementValidator], which is the only thing that
 * refuses an entry recording nothing, for the reason `SetValidator` is the only thing that
 * bounds a set.
 */
interface BodyMeasurementRepository {

    /**
     * Every entry, newest first, re-emitted as the history changes.
     *
     * Newest first because both readers want that end: the history list shows the most recent
     * entries at the top, and a chart reverses what it is handed anyway. Unpaginated — a user
     * measuring themselves weekly for a decade has five hundred rows, which is a chart's worth
     * of data rather than a list needing a `PagingSource`.
     */
    fun getAll(): Flow<List<BodyMeasurement>>

    /**
     * The most recent entry, or null when nothing has been logged.
     *
     * Its own query rather than `getAll().map { it.firstOrNull() }`: it is what pre-fills the
     * log form and what the summary tiles read, neither of which has any use for the history
     * behind it, and `LIMIT 1` is what keeps that from loading every row on the way.
     */
    fun getLatest(): Flow<BodyMeasurement?>

    /** The entry with [id], or null when there is none — what the Health Connect sync reads. */
    suspend fun get(id: Long): BodyMeasurement?

    /**
     * Every entry measured in `[measuredFrom, measuredUntil)`, oldest first — the local side of
     * the Health Connect import's duplicate check, which compares by when a figure was taken.
     */
    suspend fun getMeasuredBetween(
        measuredFrom: Long,
        measuredUntil: Long,
    ): List<BodyMeasurement>

    /**
     * How many entries measured from [measuredFrom] on sharing past data with Health Connect could
     * send: every one with a weight or a body fat, the two figures Health Connect has a record for,
     * that was not imported from Health Connect in the first place — counted per figure as well,
     * because each figure has its own permission, and an entry holding only the one not granted
     * has nothing to send.
     */
    suspend fun countToShare(measuredFrom: Long): MeasurementsToShare

    /**
     * The next [limit] of the entries [countToShare] counts that hold a figure asked for — a
     * weight where [withWeight], a body fat where [withBodyFat] — newest first, starting after the
     * position `(beforeMeasuredAt, beforeId)`; `Long.MAX_VALUE` for both is the beginning. See
     * [HealthConnectSessionRepository.getToShare], which pages the sessions the same way.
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

    /**
     * The Health Connect records an earlier import dealt with, among those measured from
     * [measuredFrom] on — what lets the import skip a reading the user has since deleted or
     * cleared, under its own id or under another app's copy of it.
     */
    suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord>

    /**
     * Stores what one Health Connect import did, in one transaction: [added] as new entries,
     * [completed] over the earlier imported entries they replace, and every one of [records] as
     * dealt with, so no later import takes it again whatever becomes of its entry. Records
     * measured before [forgetBefore] are forgotten in the same pass: no import reads that far back.
     *
     * All of it or, on a failure, none: an import that broke halfway leaves nothing behind for the
     * next one to skip.
     */
    suspend fun saveHealthConnectImport(
        added: List<BodyMeasurement>,
        completed: List<BodyMeasurement>,
        records: List<HealthConnectBodyRecord>,
        forgetBefore: Long,
    )

    /**
     * Overwrites the entry with [BodyMeasurement.id], in full.
     *
     * Every field is written, so clearing a measurement the user had recorded is done by
     * passing it as null — an update that only carried the non-null fields could never undo a
     * mis-typed waist.
     */
    suspend fun update(measurement: BodyMeasurement)

    /** Removes the entry, or does nothing when no row has that id. */
    suspend fun delete(id: Long)
}

/**
 * How many past entries sharing them with Health Connect could send, as
 * [BodyMeasurementRepository.countToShare] counts them.
 *
 * @property withWeight the entries holding a weight.
 * @property withBodyFat the entries holding a body fat.
 * @property withEither the entries holding one or both: fewer than the two above added up by the
 *   entries holding both, which are one row to send.
 */
data class MeasurementsToShare(
    val withWeight: Int,
    val withBodyFat: Int,
    val withEither: Int,
)
