package com.titan.core.domain.repository

import com.titan.core.domain.model.WorkoutSession

/**
 * What deleting a finished session needs of the store, beyond the reads [SessionRepository]
 * already offers.
 *
 * Its own interface rather than three more methods on [SessionRepository], because each answers a
 * question only the delete asks: which records the deleted session's exercises hold after it, and
 * which later sessions have to be judged again for them. See
 * [com.titan.core.domain.usecase.DeleteSessionUseCase] for why the records are derived again at
 * all.
 */
interface SessionDeletionRepository {

    /**
     * Runs [block] as one transaction over the **whole** store, as
     * [HistoryImportRepository.atomically] does: the row's delete, the records it forgets and the
     * records the replay writes land together or not at all. A delete that failed half way would
     * leave the records of the exercises it touched missing until the next session beat them.
     *
     * Every other write in the app waits for [block], so it must hold nothing but database work.
     */
    suspend fun <T> atomically(block: suspend () -> T): T

    /**
     * Deletes [session]'s row, and with it everything that cascades from it: its exercises, its
     * sets, the personal records they set, and its XP, loot and pet claims. What it dropped stays
     * owned, with no session — `collected_item.session_id` is `SET NULL`.
     *
     * A session imported from Health Connect leaves its record id behind, in the same transaction,
     * for [HealthConnectSessionRepository.getDeletedImportIds] to answer with: the import
     * recognises a record by the id on a row, and without it the next import would bring the
     * session back.
     */
    suspend fun delete(session: WorkoutSession)

    /**
     * Deletes every personal record of one of [exerciseIds] set by a session that finished at or
     * after [finishedAt], returning how many went — the records the replay derives again.
     *
     * Bounded by the session's finish rather than the record's own `achieved_at`, for the reason
     * [HistoryImportRepository.forgetRecordsOfSessionsFinishedFrom] gives: detection runs per
     * session, so a session is replayed whole.
     */
    suspend fun forgetRecords(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ): Int

    /**
     * The id of every finished session that finished at or after [finishedAt] and holds one of
     * [exerciseIds], in the order the sessions finished — and, between two that finished at the
     * same millisecond, the order they started — which is the order detection has to run them in.
     *
     * Sessions imported from Health Connect have no exercises, so none is ever among them.
     */
    suspend fun getFinishedWithExercisesFrom(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ): List<Long>
}
