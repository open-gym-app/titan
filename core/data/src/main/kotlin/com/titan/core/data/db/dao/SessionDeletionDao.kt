package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.projection.ReplayedSetRow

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
     * When the first session to finish strictly after [after] with a [prType] record of [exerciseId] that beats all those
     * of the sessions finished by then finished, or null when there is none.
     */
    @Query(
        """
        SELECT MIN(s.completed_at) FROM personal_record candidate
        JOIN workout_set ws ON ws.id = candidate.workout_set_id
        JOIN session_exercise se ON se.id = ws.session_exercise_id
        JOIN workout_session s ON s.id = se.session_id
        WHERE candidate.exercise_id = :exerciseId AND candidate.pr_type = :prType
            AND s.is_in_progress = 0 AND s.completed_at > :after
            AND $RECORD_RANK > (
                SELECT MAX($RECORD_RANK) FROM personal_record candidate
                JOIN workout_set ws ON ws.id = candidate.workout_set_id
                JOIN session_exercise se ON se.id = ws.session_exercise_id
                JOIN workout_session s ON s.id = se.session_id
                WHERE candidate.exercise_id = :exerciseId AND candidate.pr_type = :prType
                    AND s.is_in_progress = 0 AND s.completed_at <= :after
            )
        """,
    )
    suspend fun getFirstFinishWithRecordAfter(
        exerciseId: Long,
        prType: String,
        after: Long,
    ): Long?

    /**
     * The completed sets of [exerciseIds], warm-ups aside, of the sessions that finished in `[finishedFrom,
     * finishedUntil]`: in the order those finished, then started, then by id, and within one as it presents them.
     */
    @Query(
        """
        SELECT se.session_id AS session_id, se.exercise_id AS exercise_id, ws.id AS id, ws.reps AS reps,
            ws.weight AS weight, ws.duration AS duration, ws.distance AS distance, ws.completed_at AS completed_at
        FROM workout_session s
        CROSS JOIN session_exercise se ON se.session_id = s.id
        CROSS JOIN workout_set ws ON ws.session_exercise_id = se.id
        WHERE +s.is_in_progress = 0 AND s.completed_at >= :finishedFrom AND s.completed_at <= :finishedUntil
            AND +se.exercise_id IN (:exerciseIds)
            AND ws.is_completed = 1 AND ws.set_type <> 'WARMUP'
        ORDER BY s.completed_at, s.created_at, s.id, se.position, ws.set_number, ws.id
        """,
    )
    suspend fun getPerformedBetween(
        exerciseIds: List<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<ReplayedSetRow>

    /** When the finished session [skipped] places after the first to finish at or after [from] finished, or null. */
    @Query(
        """
        SELECT completed_at FROM workout_session
        WHERE +is_in_progress = 0 AND completed_at >= :from AND completed_at <= :until
        ORDER BY completed_at LIMIT 1 OFFSET :skipped
        """,
    )
    suspend fun getFinishAfter(
        from: Long,
        until: Long,
        skipped: Int,
    ): Long?
}
