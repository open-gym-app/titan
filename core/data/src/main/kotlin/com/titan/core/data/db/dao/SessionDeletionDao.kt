package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.PersonalRecordEntity

/** The queries the delete of a finished session derives records again with. They run inside its transaction. */
@Dao
interface SessionDeletionDao {

    /**
     * `PersonalRecordDao.deleteForSessionsFinishedFrom`, for the records of [exerciseIds] and sessions that finished in
     * `[finishedFrom, finishedUntil]`.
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

    /** The records [deleteForExercisesOfSessionsFinishedBetween] would delete for the same arguments. */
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

    /** Puts rows back as they were, ids included. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(records: List<PersonalRecordEntity>)

    /** Every record anchored to a set of [sessionId], read once. */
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
     * When the first finished session to finish strictly after [after] that holds a [prType] record of [exerciseId]
     * finished, or null when none has.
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
     * The id of every finished session that finished in `[finishedFrom, finishedUntil]` and holds one of [exerciseIds],
     * in the order they finished, then the order they started, then by id.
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
