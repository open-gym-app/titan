package com.titan.core.data.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.projection.PerformedExerciseRow
import com.titan.core.data.db.projection.SessionsToShareRow
import com.titan.core.data.db.projection.WeeklyTrainingRow
import kotlinx.coroutines.flow.Flow

@Suppress("TooManyFunctions")
@Dao
interface WorkoutSessionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(session: WorkoutSessionEntity): Long

    /**
     * Inserts sessions read from Health Connect, skipping any whose `health_connect_id` is already stored. Returns one
     * rowid per session, [NOT_INSERTED] for each one skipped.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImported(sessions: List<WorkoutSessionEntity>): List<Long>

    /** The session [id], if it is finished. */
    @Query("SELECT * FROM workout_session WHERE id = :id AND is_in_progress = 0 AND completed_at IS NOT NULL")
    suspend fun getFinished(id: Long): WorkoutSessionEntity?

    /** Every finished session that started in `[startedFrom, startedUntil)`, oldest first. */
    @Query(
        """
        SELECT * FROM workout_session
        WHERE created_at >= :startedFrom AND created_at < :startedUntil
            AND is_in_progress = 0 AND completed_at IS NOT NULL
        ORDER BY created_at
        """,
    )
    suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<WorkoutSessionEntity>

    /**
     * How many finished sessions not imported from Health Connect started from [startedFrom] on, logged here and from a
     * file.
     */
    @Query(
        """
        SELECT CAST(TOTAL(imported_from_file = 0) AS INTEGER) AS logged,
            CAST(TOTAL(imported_from_file = 1) AS INTEGER) AS from_files
        FROM workout_session
        WHERE created_at >= :startedFrom
            AND +is_in_progress = 0 AND completed_at IS NOT NULL AND +health_connect_id IS NULL
        """,
    )
    suspend fun countToShare(startedFrom: Long): SessionsToShareRow

    /**
     * The next [limit] sessions to share after `(beforeStartedAt, beforeId)`, newest first. The unary `+` keeps the
     * planner on the `created_at` range.
     */
    @Query(
        """
        SELECT * FROM workout_session
        WHERE created_at >= :startedFrom AND created_at <= :beforeStartedAt
            AND (created_at < :beforeStartedAt OR id < :beforeId)
            AND +is_in_progress = 0 AND completed_at IS NOT NULL AND +health_connect_id IS NULL
            AND (:includeFromFiles OR imported_from_file = 0)
        ORDER BY created_at DESC, id DESC
        LIMIT :limit
        """,
    )
    suspend fun getToShare(
        startedFrom: Long,
        includeFromFiles: Boolean,
        beforeStartedAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<WorkoutSessionEntity>

    /**
     * The discipline and activity of every exercise with at least one completed set, in each of [sessionIds]. An
     * exercise done twice in one session appears twice.
     */
    @Query(
        """
        SELECT se.session_id AS session_id, e.discipline AS discipline, e.workout_activity AS workout_activity
        FROM session_exercise se
        JOIN exercise e ON e.id = se.exercise_id
        WHERE se.session_id IN (:sessionIds)
            AND EXISTS (
                SELECT 1 FROM workout_set ws
                WHERE ws.session_exercise_id = se.id AND ws.is_completed = 1
            )
        """,
    )
    suspend fun getPerformedExercises(sessionIds: List<Long>): List<PerformedExerciseRow>

    /**
     * Stores calories read from Health Connect on the finished session [id], under [source], and returns how many rows
     * changed. `WorkoutSession.acceptsMeasuredCalories` in SQL, in the statement. Leaves `updated_at` alone.
     */
    @Query(
        """
        UPDATE workout_session SET calories = :kilocalories, calories_source = :source
        WHERE id = :id AND is_in_progress = 0 AND completed_at IS NOT NULL
            AND (
                calories_source IN (:replaceable)
                OR (calories IS NULL AND (calories_source IS NULL OR calories_source <> :cleared))
            )
        """,
    )
    suspend fun storeMeasuredCalories(
        id: Long,
        kilocalories: Int,
        source: String,
        replaceable: List<String>,
        cleared: String,
    ): Int

    /**
     * Stores a heart rate read from Health Connect on the finished session [id] and returns how many rows changed.
     * Leaves `updated_at` alone.
     */
    @Query(
        """
        UPDATE workout_session SET heart_rate_avg = :averageBpm, heart_rate_max = :maxBpm
        WHERE id = :id AND is_in_progress = 0 AND completed_at IS NOT NULL
        """,
    )
    suspend fun storeHeartRate(
        id: Long,
        averageBpm: Int,
        maxBpm: Int,
    ): Int

    @Update
    suspend fun update(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_session WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM workout_session ORDER BY created_at DESC")
    fun getAll(): Flow<List<WorkoutSessionEntity>>

    /** Paginated variant of [getAll] for the session-history screen, which grows unbounded over the app's lifetime. */
    @Query("SELECT * FROM workout_session ORDER BY created_at DESC")
    fun getAllPaginated(): PagingSource<Int, WorkoutSessionEntity>

    @Query("SELECT * FROM workout_session WHERE id = :id")
    fun getById(id: Long): Flow<WorkoutSessionEntity?>

    /**
     * How many sessions had finished by [atMillis], inclusive. Leaves out sessions imported from Health Connect, which
     * earn no achievements.
     */
    @Query(
        """
        SELECT COUNT(*) FROM workout_session
        WHERE is_in_progress = 0 AND completed_at <= :atMillis AND health_connect_id IS NULL
        """,
    )
    suspend fun countFinishedBy(atMillis: Long): Int

    /** The in-progress session touched most recently, or null. Ignores ids at or below zero. */
    @Query(
        """
        SELECT * FROM workout_session
        WHERE is_in_progress = 1 AND id > 0
        ORDER BY last_active_at DESC
        LIMIT 1
        """,
    )
    fun getActive(): Flow<WorkoutSessionEntity?>

    /**
     * Distinct days trained and sessions finished per Monday (UTC) week, over the days `[startEpochDay,
     * endEpochDayExclusive)`. Buckets and filter as in [WorkoutSetDao.getVolumeByWeek]. Weeks without a session have no
     * row.
     */
    @Query(
        """
        SELECT
            (s.completed_at / 86400000) - (((s.completed_at / 86400000) + 3) % 7) AS week_start,
            COUNT(DISTINCT s.completed_at / 86400000) AS training_days,
            COUNT(*) AS session_count
        FROM workout_session s
        WHERE s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= 0
            AND s.completed_at >= :startEpochDay * 86400000
            AND s.completed_at < :endEpochDayExclusive * 86400000
        GROUP BY week_start
        ORDER BY week_start ASC
        """,
    )
    fun getTrainingByWeek(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<List<WeeklyTrainingRow>>

    /** Whether the user has ever finished a session. */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM workout_session
            WHERE is_in_progress = 0 AND completed_at IS NOT NULL
        )
        """,
    )
    fun hasFinishedSession(): Flow<Boolean>

    /**
     * Time spent in sessions finished over the days `[startEpochDay, endEpochDayExclusive)`, in milliseconds. Each
     * session counts for at least zero.
     */
    @Query(
        """
        SELECT CAST(TOTAL(MAX(s.completed_at - s.created_at, 0)) AS INTEGER)
        FROM workout_session s
        WHERE s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= :startEpochDay * 86400000
            AND s.completed_at < :endEpochDayExclusive * 86400000
        """,
    )
    fun getTrainingMillis(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<Long>

    /**
     * How many sessions finished over the days `[startEpochDay, endEpochDayExclusive)`. Leaves out sessions imported
     * from Health Connect, which earn no quest XP.
     */
    @Query(
        """
        SELECT COUNT(*)
        FROM workout_session s
        WHERE s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.health_connect_id IS NULL
            AND s.completed_at >= :startEpochDay * 86400000
            AND s.completed_at < :endEpochDayExclusive * 86400000
        """,
    )
    fun countFinishedIn(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Flow<Int>

    /** The day the user's first finished session ended, or null when there is none. */
    @Query(
        """
        SELECT MIN(completed_at / 86400000)
        FROM workout_session
        WHERE is_in_progress = 0 AND completed_at IS NOT NULL AND completed_at >= 0
        """,
    )
    fun getFirstTrainingDay(): Flow<Long?>
}
