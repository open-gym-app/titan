package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.projection.ExerciseTagNameRow
import com.titan.core.data.db.projection.PersonalRecordEntryRow
import com.titan.core.data.db.projection.RecordTallyRow
import com.titan.core.domain.validation.SetValidator
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalRecordDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: PersonalRecordEntity): Long

    /** Deletes every record set in a session finished at or after [finishedAt] and returns how many went. */
    @Query(
        """
        DELETE FROM personal_record WHERE workout_set_id IN (
            SELECT ws.id FROM workout_set ws
            JOIN session_exercise se ON se.id = ws.session_exercise_id
            JOIN workout_session s ON s.id = se.session_id
            WHERE s.is_in_progress = 0 AND s.completed_at >= :finishedAt
        )
        """,
    )
    suspend fun deleteForSessionsFinishedFrom(finishedAt: Long): Int

    /**
     * Writes [record] only if [isBetter] accepts the current row for its exercise and type, in one transaction. Returns
     * the new row's id, or null if rejected.
     */
    @Transaction
    suspend fun insertIfBetter(
        exerciseId: Long,
        prType: String,
        record: PersonalRecordEntity,
        isBetter: (current: PersonalRecordEntity?) -> Boolean,
    ): Long? {
        val current = getLatestByTypeOnce(exerciseId, prType)
        if (!isBetter(current)) return null
        return insert(record)
    }

    /** [insertIfBetter] for each of [candidates] in turn, in one transaction and one insert. */
    @Transaction
    suspend fun insertEachIfBetter(
        candidates: List<PersonalRecordEntity>,
        isBetter: (candidate: PersonalRecordEntity, current: PersonalRecordEntity?) -> Boolean,
    ) {
        val latest = HashMap<Pair<Long, String>, PersonalRecordEntity?>()
        val accepted = candidates.filter { candidate ->
            val kind = candidate.exerciseId to candidate.prType
            val current = if (kind in latest) latest[kind] else getLatestByTypeOnce(kind.first, kind.second)
            isBetter(candidate, current).also { better ->
                latest[kind] = candidate.takeIf { better && (current == null || it.achievedAt >= current.achievedAt) }
                    ?: current
            }
        }
        insertAll(accepted)
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(records: List<PersonalRecordEntity>)

    /** How many records are on file. */
    @Query("SELECT COUNT(*) FROM personal_record")
    suspend fun count(): Int

    /** How many records were achieved in `[startEpochMillis, endEpochMillisExclusive)`, and across how many exercises. */
    @Query(
        """
        SELECT
            COUNT(*) AS record_count,
            COUNT(DISTINCT exercise_id) AS exercise_count
        FROM personal_record
        WHERE achieved_at >= :startEpochMillis AND achieved_at < :endEpochMillisExclusive
        """,
    )
    fun getRecordTally(
        startEpochMillis: Long,
        endEpochMillisExclusive: Long,
    ): Flow<RecordTallyRow>

    @Query("SELECT * FROM personal_record WHERE exercise_id = :exerciseId ORDER BY achieved_at DESC, id DESC")
    fun getByExercise(exerciseId: Long): Flow<List<PersonalRecordEntity>>

    @Query(
        """
        SELECT * FROM personal_record
        WHERE exercise_id = :exerciseId AND pr_type = :prType
        ORDER BY achieved_at DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestByTypeOnce(
        exerciseId: Long,
        prType: String,
    ): PersonalRecordEntity?

    /**
     * One window of every record, newest first, with what each one beat and where it was set. `previous_value` must
     * pick the same figure per kind as `PersonalRecord.rankedFigure`, with paces rounded as `paceOf` does. See
     * PERSISTENCE.md before changing the shape.
     *
     * @param type the kind to list, or null for all of them.
     * @param limit how many rows to return.
     * @param offset how many to skip.
     */
    @Query(
        """
        SELECT
            record.id AS id,
            record.exercise_id AS exercise_id,
            record.workout_set_id AS workout_set_id,
            record.pr_type AS pr_type,
            record.weight AS weight,
            record.reps AS reps,
            record.distance AS distance,
            record.duration AS duration,
            record.estimated_1rm AS estimated_1rm,
            record.achieved_at AS achieved_at,
            (
                SELECT
                    CASE previous.pr_type
                        WHEN 'MAX_WEIGHT' THEN previous.weight
                        WHEN 'MAX_VOLUME' THEN previous.weight
                        WHEN 'MAX_REPS' THEN previous.reps
                        WHEN 'ESTIMATED_1RM' THEN previous.estimated_1rm
                        WHEN 'MAX_WEIGHTED_HOLD' THEN previous.weight
                        WHEN 'MAX_DISTANCE' THEN previous.distance
                        WHEN 'MAX_DURATION' THEN previous.duration
                        WHEN 'BEST_PACE' THEN CASE
                            WHEN previous.duration BETWEEN 1 AND ${SetValidator.DURATION_MAX_SECONDS}
                                AND previous.distance BETWEEN 1 AND ${SetValidator.DISTANCE_MAX_CM}
                            THEN (previous.duration * 1000000000 + previous.distance / 2) / previous.distance
                        END
                    END
                FROM personal_record AS previous
                WHERE previous.exercise_id = record.exercise_id
                    AND previous.pr_type = record.pr_type
                    AND previous.achieved_at <= record.achieved_at
                    AND (
                        previous.achieved_at < record.achieved_at
                        OR previous.id < record.id
                    )
                ORDER BY previous.achieved_at DESC, previous.id DESC
                LIMIT 1
            ) AS previous_value,
            exercise.name AS exercise_name,
            CASE
                WHEN session_exercise.session_id IS NOT NULL
                    AND session_exercise.session_id = (
                        SELECT id FROM workout_session
                        WHERE +is_in_progress = 0 AND completed_at IS NOT NULL AND +health_connect_id IS NULL
                        ORDER BY completed_at DESC
                        LIMIT 1
                    )
                THEN 1 ELSE 0
            END AS is_recent
        FROM (
            SELECT * FROM personal_record
            WHERE :type IS NULL OR pr_type = :type
            ORDER BY achieved_at DESC, id DESC
            LIMIT :limit OFFSET :offset
        ) AS record
        LEFT JOIN exercise ON exercise.id = record.exercise_id
        LEFT JOIN workout_set ON workout_set.id = record.workout_set_id
        LEFT JOIN session_exercise ON session_exercise.id = workout_set.session_exercise_id
        ORDER BY record.achieved_at DESC, record.id DESC
        """,
    )
    suspend fun getRecordsPage(
        type: String?,
        limit: Int,
        offset: Int,
    ): List<PersonalRecordEntryRow>

    /** How many records exist, re-emitted whenever the table changes. */
    @Query("SELECT COUNT(*) FROM personal_record")
    fun observeCount(): Flow<Int>

    /** The session whose records [getRecordsPage] marks as recent, or null before the first one is finished. */
    @Query(
        """
        SELECT id FROM workout_session
        WHERE is_in_progress = 0 AND completed_at IS NOT NULL AND health_connect_id IS NULL
        ORDER BY completed_at DESC
        LIMIT 1
        """,
    )
    fun observeLastFinishedSessionId(): Flow<Long?>

    /** The name of every exercise holding a record, in exercise id order. */
    @Query(
        """
        SELECT name FROM exercise
        WHERE EXISTS (SELECT 1 FROM personal_record WHERE personal_record.exercise_id = exercise.id)
        ORDER BY id ASC
        """,
    )
    fun observeRecordedExerciseNames(): Flow<List<String>>

    /**
     * One record per exercise: the one ranked first by [HEADLINE_RANK], the latest within a kind. Steps from one
     * recorded exercise to the next, and stops at the first kind each has.
     */
    @Query(
        """
        WITH RECURSIVE recorded(exercise_id) AS (
            SELECT MIN(exercise_id) FROM personal_record
            UNION ALL
            SELECT (SELECT MIN(exercise_id) FROM personal_record WHERE exercise_id > recorded.exercise_id)
            FROM recorded WHERE recorded.exercise_id IS NOT NULL
        )
        SELECT * FROM personal_record
        WHERE id IN (
            SELECT COALESCE(
                $LATEST_OF 'MAX_WEIGHT' $ONE,
                $LATEST_OF 'MAX_REPS' $ONE,
                $LATEST_OF 'MAX_DISTANCE' $ONE,
                $LATEST_OF 'BEST_PACE' $ONE,
                $LATEST_OF 'MAX_DURATION' $ONE,
                $LATEST_OF 'MAX_WEIGHTED_HOLD' $ONE,
                $LATEST_OF 'ESTIMATED_1RM' $ONE,
                $LATEST_OF 'MAX_VOLUME' $ONE
            )
            FROM recorded
        )
        """,
    )
    fun getHeadlineRecords(): Flow<List<PersonalRecordEntity>>

    /** Every record [sessionId]'s sets earned, in the session's exercise order and then by [HEADLINE_RANK]. */
    @Query(
        """
        SELECT personal_record.* FROM personal_record
        INNER JOIN workout_set ON workout_set.id = personal_record.workout_set_id
        INNER JOIN session_exercise ON session_exercise.id = workout_set.session_exercise_id
        WHERE session_exercise.session_id = :sessionId
        ORDER BY session_exercise.position ASC, $HEADLINE_RANK ASC, personal_record.id ASC
        """,
    )
    fun getBySession(sessionId: Long): Flow<List<PersonalRecordEntity>>

    /** Which of [sessionIds] set at least one record, of any kind. Reads the sets of those sessions only. */
    @Query(
        """
        SELECT DISTINCT session_exercise.session_id FROM session_exercise
        CROSS JOIN workout_set ON workout_set.session_exercise_id = session_exercise.id
        CROSS JOIN personal_record ON personal_record.workout_set_id = workout_set.id
        WHERE session_exercise.session_id IN (:sessionIds)
        """,
    )
    fun observeSessionIdsWithRecords(sessionIds: List<Long>): Flow<List<Long>>

    /** Every exercise carrying one of [tagNames], one row per exercise and tag. */
    @Query(EXERCISE_TAGS_QUERY)
    fun observeExerciseTags(tagNames: List<String>): Flow<List<ExerciseTagNameRow>>

    @Query(EXERCISE_TAGS_QUERY)
    suspend fun getExerciseTags(tagNames: List<String>): List<ExerciseTagNameRow>
}

/** Shared by [PersonalRecordDao.observeExerciseTags] and [PersonalRecordDao.getExerciseTags]. */
private const val EXERCISE_TAGS_QUERY = """
    SELECT et.exercise_id AS exercise_id, t.name AS tag_name
    FROM exercise_tag et
    INNER JOIN tag t ON t.id = et.tag_id
    WHERE t.name IN (:tagNames)
"""

/** With [ONE] after a kind, the id of the latest record of that kind of an exercise of `recorded`. */
private const val LATEST_OF = """
    (SELECT candidate.id FROM personal_record candidate
    WHERE candidate.exercise_id = recorded.exercise_id AND candidate.pr_type =
"""
private const val ONE = "ORDER BY candidate.achieved_at DESC, candidate.id ASC LIMIT 1)"

/** Sort key for which of an exercise's records is the headline, lower first. `pr_type` is unqualified. */
private const val HEADLINE_RANK = """
    CASE pr_type
        WHEN 'MAX_WEIGHT' THEN 0
        WHEN 'MAX_REPS' THEN 1
        WHEN 'MAX_DISTANCE' THEN 2
        WHEN 'BEST_PACE' THEN 3
        WHEN 'MAX_DURATION' THEN 4
        WHEN 'MAX_WEIGHTED_HOLD' THEN 5
        WHEN 'ESTIMATED_1RM' THEN 6
        WHEN 'MAX_VOLUME' THEN 7
        ELSE 8
    END
"""
