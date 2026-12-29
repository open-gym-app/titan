package com.titan.core.data.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.titan.core.data.db.entity.WorkoutSetEntity
import com.titan.core.data.db.projection.ExerciseAttemptRow
import com.titan.core.data.db.projection.MuscleVolumeRow
import com.titan.core.data.db.projection.PerformedSetRow
import com.titan.core.data.db.projection.PreviousSetRow
import com.titan.core.data.db.projection.SessionTotalsRow
import com.titan.core.data.db.projection.TrainedExerciseRow
import com.titan.core.data.db.projection.WeeklyVolumeRow
import kotlinx.coroutines.flow.Flow

/** The `workout_set` table and its aggregates. */
@Dao
@Suppress("TooManyFunctions")
interface WorkoutSetDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(set: WorkoutSetEntity): Long

    /** Inserts several sets in one transaction, returning their ids in the order given. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(sets: List<WorkoutSetEntity>): List<Long>

    @Update
    suspend fun update(set: WorkoutSetEntity)

    /** Rewrites several sets in one transaction. */
    @Update
    suspend fun updateAll(sets: List<WorkoutSetEntity>)

    @Query("DELETE FROM workout_set WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM workout_set WHERE session_exercise_id = :sessionExerciseId ORDER BY set_number ASC")
    fun getBySessionExercise(sessionExerciseId: Long): Flow<List<WorkoutSetEntity>>

    /** Every set logged against [sessionId], in the order the session presents them. */
    @Query(
        """
        SELECT ws.* FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        WHERE se.session_id = :sessionId
        ORDER BY se.position ASC, ws.set_number ASC
        """,
    )
    fun getBySession(sessionId: Long): Flow<List<WorkoutSetEntity>>

    /**
     * The completed sets of session [sessionId] that hold a distance, an elevation gain or a step count, oldest first —
     * the ones the Health Connect sync writes figures for.
     */
    @Query(
        """
        SELECT ws.* FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        WHERE se.session_id = :sessionId AND ws.is_completed = 1
            AND (ws.distance IS NOT NULL OR ws.elevation_gain IS NOT NULL OR ws.steps IS NOT NULL)
        ORDER BY ws.id
        """,
    )
    suspend fun getCardioSetsOfSession(sessionId: Long): List<WorkoutSetEntity>

    /**
     * Every completed set of session [sessionId] with its exercise's name, discipline and activity, in the order the
     * sets were added.
     */
    @Query(
        """
        SELECT ws.*, e.name AS exercise_name, e.discipline AS exercise_discipline,
            e.workout_activity AS exercise_activity
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN exercise e ON se.exercise_id = e.id
        WHERE se.session_id = :sessionId AND ws.is_completed = 1
        ORDER BY ws.id
        """,
    )
    suspend fun getPerformedSetsOfSession(sessionId: Long): List<PerformedSetRow>

    /**
     * The working sets last performed for each exercise of [sessionId], in any other session. The slot is picked per
     * `session_exercise`, the newest with a qualifying set. `last_slot` is driven by today's exercises.
     */
    @Query(
        """
        WITH last_slot AS (
            SELECT
                today.exercise_id AS exercise_id,
                (
                    SELECT prev.id
                    FROM session_exercise prev
                    INNER JOIN workout_session s ON s.id = prev.session_id
                    WHERE prev.exercise_id = today.exercise_id
                        AND prev.session_id <> :sessionId
                        AND EXISTS (
                            SELECT 1 FROM workout_set pws
                            WHERE pws.session_exercise_id = prev.id
                                AND pws.is_completed = 1
                                AND pws.set_type <> 'WARMUP'
                        )
                    ORDER BY s.created_at DESC, prev.position DESC, prev.id DESC
                    LIMIT 1
                ) AS slot_id
            FROM (
                SELECT DISTINCT exercise_id FROM session_exercise WHERE session_id = :sessionId
            ) today
        )
        SELECT ws.*, last_slot.exercise_id AS exercise_id
        FROM last_slot
        INNER JOIN workout_set ws ON ws.session_exercise_id = last_slot.slot_id
        WHERE ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
        ORDER BY last_slot.exercise_id ASC, ws.set_number ASC
        """,
    )
    fun getPreviousSetsForSession(sessionId: Long): Flow<List<PreviousSetRow>>

    /**
     * The working sets of the [limit] most recent slots that performed [exerciseId], newest slot first, excluding
     * session [sessionId] unless null. Slots and sets qualify as in [getPreviousSetsForSession].
     */
    @Query(
        """
        SELECT ws.*
        FROM workout_set ws
        INNER JOIN session_exercise se ON se.id = ws.session_exercise_id
        INNER JOIN workout_session s ON s.id = se.session_id
        WHERE se.id IN (
            SELECT prev.id
            FROM session_exercise prev
            INNER JOIN workout_session ps ON ps.id = prev.session_id
            WHERE prev.exercise_id = :exerciseId
                AND (:sessionId IS NULL OR prev.session_id <> :sessionId)
                AND EXISTS (
                    SELECT 1 FROM workout_set pws
                    WHERE pws.session_exercise_id = prev.id
                        AND pws.is_completed = 1
                        AND pws.set_type <> 'WARMUP'
                )
            ORDER BY ps.created_at DESC, prev.position DESC, prev.id DESC
            LIMIT :limit
        )
            AND ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
        ORDER BY s.created_at DESC, se.position DESC, se.id DESC, ws.set_number ASC
        """,
    )
    fun getRecentSetsByExercise(
        exerciseId: Long,
        sessionId: Long?,
        limit: Int,
    ): Flow<List<WorkoutSetEntity>>

    /**
     * Every session's count, volume, time and distance of completed sets, one row each. A session with no completed set
     * has no row.
     */
    @Query(
        """
        SELECT
            se.session_id AS session_id,
            COUNT(*) AS total_sets,
            CAST(TOTAL(COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)) AS INTEGER) AS total_volume,
            CAST(TOTAL(COALESCE(ws.duration, 0)) AS INTEGER) AS timed_seconds,
            CAST(TOTAL(COALESCE(ws.distance, 0)) AS INTEGER) AS total_distance
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        WHERE ws.is_completed = 1
        GROUP BY se.session_id
        """,
    )
    fun getTotalsBySession(): Flow<List<SessionTotalsRow>>

    /**
     * The distance of every completed set in sessions finished by [atMillis], inclusive. A pass over the whole history.
     */
    @Query(
        """
        SELECT CAST(TOTAL(COALESCE(ws.distance, 0)) AS INTEGER)
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON se.session_id = s.id
        WHERE ws.is_completed = 1 AND s.is_in_progress = 0 AND s.completed_at <= :atMillis
        """,
    )
    suspend fun getDistanceFinishedBy(atMillis: Long): Long

    @Query(
        """
        SELECT ws.* FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        WHERE se.exercise_id = :exerciseId AND ws.is_completed = 1
        ORDER BY ws.completed_at DESC
        """,
    )
    fun getHistoryByExercise(exerciseId: Long): Flow<List<WorkoutSetEntity>>

    /** Paginated variant of [getHistoryByExercise]. */
    @Query(
        """
        SELECT ws.* FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        WHERE se.exercise_id = :exerciseId AND ws.is_completed = 1
        ORDER BY ws.completed_at DESC
        """,
    )
    fun getHistoryByExercisePaginated(exerciseId: Long): PagingSource<Int, WorkoutSetEntity>

    /**
     * Volume per Monday (UTC) week over the days `[startEpochDay, endEpochDayExclusive)`, completed sets of finished
     * sessions only, bucketed by the day the session finished. Epoch day 0 was a Thursday. Sessions before 1970 are
     * left out. A range that isn't aligned to Mondays returns partial weeks.
     */
    @Query(
        """
        SELECT
            (s.completed_at / 86400000) - (((s.completed_at / 86400000) + 3) % 7) AS week_start,
            CAST(TOTAL(COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)) AS INTEGER) AS total_volume
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON s.id = se.session_id
        WHERE ws.is_completed = 1
            AND s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= 0
            AND s.completed_at >= :startEpochDay * 86400000
            AND s.completed_at < :endEpochDayExclusive * 86400000
        GROUP BY week_start
        ORDER BY week_start ASC
        """,
    )
    fun getVolumeByWeek(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<List<WeeklyVolumeRow>>

    /** Volume over the days `[startEpochDay, endEpochDayExclusive)`, in milligram-reps. */
    @Query(
        """
        SELECT CAST(TOTAL(COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)) AS INTEGER)
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON s.id = se.session_id
        WHERE ws.is_completed = 1
            AND s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= :startEpochDay * 86400000
            AND s.completed_at < :endEpochDayExclusive * 86400000
        """,
    )
    fun getVolumeIn(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<Long>

    /**
     * Volume and set count per muscle group over the days `[startEpochDay, endEpochDayExclusive)`, on
     * [getVolumeByWeek]'s filter. A set credits every muscle its exercise trains.
     */
    @Query(
        """
        SELECT
            mg.id AS muscle_group_id,
            mg.name AS muscle_group_name,
            CAST(TOTAL(COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)) AS INTEGER) AS total_volume,
            CAST(TOTAL(
                CASE WHEN emg.is_primary = 1
                    THEN COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)
                    ELSE (COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)) / 2
                END
            ) AS INTEGER) AS weighted_volume,
            COUNT(*) AS set_count,
            MAX(emg.is_primary) AS worked_directly
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON s.id = se.session_id
        INNER JOIN exercise_muscle_group emg ON emg.exercise_id = se.exercise_id
        INNER JOIN muscle_group mg ON mg.id = emg.muscle_group_id
        WHERE ws.is_completed = 1
            AND s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= :startEpochDay * 86400000
            AND s.completed_at < :endEpochDayExclusive * 86400000
        GROUP BY mg.id, mg.name
        ORDER BY total_volume DESC, mg.name ASC
        """,
    )
    fun getVolumeByMuscleGroup(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<List<MuscleVolumeRow>>

    /** How many working sets of [exerciseId] were completed in finished sessions. Warm-ups excluded. */
    @Query(
        """
        SELECT COUNT(*) FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId
            AND ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
            AND s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
        """,
    )
    fun countSetsByExercise(exerciseId: Long): Flow<Int>

    /**
     * One row per session [exerciseId] was performed in over the days `[startEpochDay, endEpochDayExclusive)`, oldest
     * first. Two slots of one session are one attempt. The top set is the heaviest, then the most reps, the furthest,
     * the longest, the earliest.
     */
    @Query(
        """
        WITH attempt AS (
            SELECT
                se.session_id AS session_id,
                s.completed_at AS finished_at,
                COUNT(*) AS set_count,
                CAST(TOTAL(COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)) AS INTEGER) AS total_volume,
                CAST(TOTAL(COALESCE(ws.duration, 0)) AS INTEGER) AS timed_seconds,
                CAST(TOTAL(COALESCE(ws.distance, 0)) AS INTEGER) AS total_distance,
                MIN(ws.completed_at) AS first_set_at
            FROM workout_set ws
            INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
            INNER JOIN workout_session s ON s.id = se.session_id
            WHERE se.exercise_id = :exerciseId
                AND ws.is_completed = 1
                AND ws.set_type <> 'WARMUP'
                AND s.is_in_progress = 0
                AND s.completed_at IS NOT NULL
                AND s.completed_at >= :startEpochDay * 86400000
                AND s.completed_at < :endEpochDayExclusive * 86400000
            GROUP BY se.session_id
        )
        SELECT
            attempt.session_id AS session_id,
            attempt.finished_at AS finished_at,
            attempt.set_count AS set_count,
            attempt.total_volume AS total_volume,
            attempt.timed_seconds AS timed_seconds,
            attempt.total_distance AS total_distance,
            attempt.first_set_at AS first_set_at,
            top.weight AS top_weight,
            top.reps AS top_reps,
            top.duration AS top_duration,
            top.distance AS top_distance
        FROM attempt
        LEFT JOIN workout_set top ON top.id = (
            SELECT candidate.id
            FROM workout_set candidate
            INNER JOIN session_exercise cse ON candidate.session_exercise_id = cse.id
            WHERE cse.session_id = attempt.session_id
                AND cse.exercise_id = :exerciseId
                AND candidate.is_completed = 1
                AND candidate.set_type <> 'WARMUP'
            ORDER BY
                COALESCE(candidate.weight, 0) DESC,
                COALESCE(candidate.reps, 0) DESC,
                COALESCE(candidate.distance, 0) DESC,
                COALESCE(candidate.duration, 0) DESC,
                candidate.id ASC
            LIMIT 1
        )
        ORDER BY attempt.finished_at ASC, attempt.session_id ASC
        """,
    )
    fun getAttemptsByExercise(
        exerciseId: Long,
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<List<ExerciseAttemptRow>>

    /** Every exercise with a completed working set, most recently trained first. */
    @Query(
        """
        SELECT
            se.exercise_id AS exercise_id,
            e.name AS name,
            COUNT(*) AS set_count,
            MAX(s.completed_at) AS last_performed_at
        FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON s.id = se.session_id
        INNER JOIN exercise e ON e.id = se.exercise_id
        WHERE ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
            AND s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
        GROUP BY se.exercise_id, e.name
        ORDER BY last_performed_at DESC, e.name ASC
        """,
    )
    fun getTrainedExercises(): Flow<List<TrainedExerciseRow>>
}
