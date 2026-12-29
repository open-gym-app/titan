package com.titan.core.domain.repository

import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.WorkoutSession

/** What deleting a finished session needs of the store, beyond the reads [SessionRepository] already offers. */
interface SessionDeletionRepository {

    /**
     * Runs [block] as one transaction over the whole store, as [HistoryImportRepository.atomically] does: the row's
     * delete, the records it forgets and the records the replay writes land together or not at all.
     */
    suspend fun <T> atomically(block: suspend () -> T): T

    /**
     * Deletes [session]'s row, and with it everything that cascades from it: its exercises, its sets, the personal
     * records they set, and its XP, loot and pet claims. What it dropped stays owned, with no session —
     * `collected_item.session_id` is `SET NULL`.
     */
    suspend fun delete(session: WorkoutSession)

    /** The kinds of record [sessionId]'s sets hold, by catalogue exercise. */
    suspend fun getRecordTypes(sessionId: Long): Map<Long, Set<PrType>>

    /**
     * When the first session to finish strictly after [after] that holds a [type] record of [exerciseId] finished, or
     * null when none has.
     */
    suspend fun getNextRecordFinish(
        exerciseId: Long,
        type: PrType,
        after: Long,
    ): Long?

    /**
     * Deletes every personal record of one of [exerciseIds] set by a session that finished in `[finishedFrom,
     * finishedUntil]`, both ends included — the records [replay] derives again — and runs [replay] with the records
     * those exercises hold from later sessions held aside, then puts those back exactly as they were.
     */
    suspend fun replayRecords(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
        replay: suspend () -> Unit,
    )

    /**
     * The id of every finished session that finished in `[finishedFrom, finishedUntil]`, both ends included, and holds
     * one of [exerciseIds], in the order the sessions finished — and, between two that finished at the same
     * millisecond, the order they started.
     */
    suspend fun getFinishedWithExercisesBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<Long>
}
