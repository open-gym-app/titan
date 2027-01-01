package com.titan.core.domain.repository

import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.RecordTally
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** The personal records the PR engine ([com.titan.core.domain.usecase.PrDetectionUseCase]) writes. */
interface PersonalRecordRepository {

    /** The headline record of each exercise, keyed by exercise id. */
    fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>>

    /** Every record on file for [exerciseId], most recently achieved first. */
    fun getRecordsForExercise(exerciseId: Long): Flow<List<PersonalRecord>>

    /**
     * Every record [sessionId] set — every kind, not only the headline one — in the order the session performed its
     * exercises, and within one exercise in [getHeadlineRecords]'s order of preference.
     */
    fun getRecordsForSession(sessionId: Long): Flow<List<PersonalRecord>>

    /** Which of [sessionIds] set at least one record, of any kind. */
    fun observeSessionsWithRecords(sessionIds: Collection<Long>): Flow<Set<Long>>

    /** How many records the user has ever broken, per record and not per session. Counts no further than [atMost]. */
    suspend fun count(atMost: Int): Int

    /**
     * One window of the records list: every record across every exercise, newest first, with the best figure before
     * each one and the name it was set on.
     *
     * @param type the kind to list, or null for all of them.
     * @param offset how many rows to skip.
     * @param limit how many to return.
     */
    suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry>

    /** How many records exist, re-emitted whenever anything [getRecordsPage] returns may have changed. */
    fun observeRecordCount(): Flow<Int>

    /** How many records were broken over [days], and across how many exercises. */
    fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally>

    /**
     * Writes [record] as [exerciseId]'s new record of [type], but only if [isBetter] says it beats the best one
     * already on file — and returns it (with its id) if so, or null if it did not.
     */
    suspend fun insertIfBetter(
        exerciseId: Long,
        type: PrType,
        record: PersonalRecord,
        isBetter: (current: PersonalRecord?) -> Boolean,
    ): PersonalRecord?

    /**
     * [insertIfBetter] for each of [candidates] in turn, as one atomic operation. A candidate is compared with the ones
     * accepted before it.
     *
     * @param isBetter must depend on nothing but its arguments.
     */
    suspend fun insertEachIfBetter(
        candidates: List<PersonalRecord>,
        isBetter: (candidate: PersonalRecord, current: PersonalRecord?) -> Boolean,
    )
}
