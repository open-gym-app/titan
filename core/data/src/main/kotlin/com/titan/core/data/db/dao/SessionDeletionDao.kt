package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.PersonalRecordEntity

/**
 * The queries the delete of a finished session derives records again with — see
 * `SessionDeletionRepositoryImpl` and `DeleteSessionUseCase`.
 *
 * A DAO of their own, as backup's are, rather than more methods on [PersonalRecordDao] and
 * [WorkoutSessionDao]: each answers a question only the delete asks, and the screens' DAOs stay
 * the reads and writes the screens make. They run inside the delete's transaction, which every
 * DAO of the one database joins.
 */
@Dao
interface SessionDeletionDao {

    /**
     * `PersonalRecordDao.deleteForSessionsFinishedFrom`, narrowed to the records of [exerciseIds]
     * and to sessions that finished in `[finishedFrom, finishedUntil]` — see
     * `SessionDeletionRepository.replayRecords` for why the delete of a finished session derives
     * again only the records it shaped.
     *
     * Driven from the records rather than from the sets: `personal_record(exercise_id, …)` finds
     * the exercises' records, and each is one primary-key probe of its set, slot and session,
     * where a list of every set in the range would be most of `workout_set` for an old session.
     */
    @Query(
        """
        DELETE FROM personal_record WHERE id IN (
            SELECT pr.id FROM personal_record pr
            JOIN workout_set ws ON ws.id = pr.workout_set_id
            JOIN session_exercise se ON se.id = ws.session_exercise_id
            JOIN workout_session s ON s.id = se.session_id
            WHERE pr.exercise_id IN (:exerciseIds) AND s.is_in_progress = 0
                AND s.completed_at >= :finishedFrom AND s.completed_at <= :finishedUntil
        )
        """,
    )
    suspend fun deleteForExercisesOfSessionsFinishedBetween(
        exerciseIds: List<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): Int

    /**
     * The records [deleteForExercisesOfSessionsFinishedBetween] would delete for the same
     * arguments, read rather than deleted — what the delete of a finished session holds aside
     * while it judges the stretch before them, to put back as the same rows. Driven from the
     * records, for the same reason.
     */
    @Query(
        """
        SELECT pr.* FROM personal_record pr
        JOIN workout_set ws ON ws.id = pr.workout_set_id
        JOIN session_exercise se ON se.id = ws.session_exercise_id
        JOIN workout_session s ON s.id = se.session_id
        WHERE pr.exercise_id IN (:exerciseIds) AND s.is_in_progress = 0
            AND s.completed_at >= :finishedFrom AND s.completed_at <= :finishedUntil
        """,
    )
    suspend fun getForExercisesOfSessionsFinishedBetween(
        exerciseIds: List<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<PersonalRecordEntity>

    /** Puts rows back as they were, ids included — see [getForExercisesOfSessionsFinishedBetween]. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(records: List<PersonalRecordEntity>)

    /**
     * Every record anchored to a set of [sessionId], as a one-shot — `PersonalRecordDao.getBySession`
     * without its order or its `Flow`, for the delete of a finished session, which reads what the session held
     * inside its transaction.
     */
    @Query(
        """
        SELECT pr.* FROM personal_record pr
        INNER JOIN workout_set ws ON ws.id = pr.workout_set_id
        INNER JOIN session_exercise se ON se.id = ws.session_exercise_id
        WHERE se.session_id = :sessionId
        """,
    )
    suspend fun getBySessionOnce(sessionId: Long): List<PersonalRecordEntity>

    /**
     * When the first finished session to finish strictly after [after] that holds a [prType]
     * record of [exerciseId] finished, or null when none has. Through
     * `personal_record(exercise_id, …)` to the exercise's records, then a primary-key probe each.
     */
    @Query(
        """
        SELECT MIN(s.completed_at) FROM personal_record pr
        JOIN workout_set ws ON ws.id = pr.workout_set_id
        JOIN session_exercise se ON se.id = ws.session_exercise_id
        JOIN workout_session s ON s.id = se.session_id
        WHERE pr.exercise_id = :exerciseId AND pr.pr_type = :prType
            AND s.is_in_progress = 0 AND s.completed_at > :after
        """,
    )
    suspend fun getFirstFinishWithRecordAfter(
        exerciseId: Long,
        prType: String,
        after: Long,
    ): Long?

    /**
     * The id of every finished session that finished in `[finishedFrom, finishedUntil]` and holds
     * one of [exerciseIds], in the order they finished, then the order they started, then by id.
     *
     * What a deleted session's records are derived again over — see `DeleteSessionUseCase`. The
     * sessions finished in the range are a scan of `workout_session`, which nothing indexes by
     * `completed_at`; it runs once per delete rather than on a screen, and each candidate is then
     * one probe of the `session_exercise(session_id)` index. The `id` tiebreak only makes the
     * order total, for two sessions that started and finished at the same millisecond.
     */
    @Query(
        """
        SELECT s.id FROM workout_session s
        WHERE s.is_in_progress = 0 AND s.completed_at IS NOT NULL
            AND s.completed_at >= :finishedFrom AND s.completed_at <= :finishedUntil
            AND EXISTS (
                SELECT 1 FROM session_exercise se
                WHERE se.session_id = s.id AND se.exercise_id IN (:exerciseIds)
            )
        ORDER BY s.completed_at, s.created_at, s.id
        """,
    )
    suspend fun getFinishedWithExercisesBetween(
        exerciseIds: List<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<Long>
}
