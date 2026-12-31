package com.titan.core.data.db

import android.database.Cursor

/** The aggregates as first written: one pass over the raw rows, which the ones in use must agree with. */
object ReferenceQueries {

    /** `?1` is the exercise, `[?2, ?3)` the days. */
    const val ATTEMPTS = """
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
            WHERE se.exercise_id = ?1
                AND ws.is_completed = 1
                AND ws.set_type <> 'WARMUP'
                AND s.is_in_progress = 0
                AND s.completed_at IS NOT NULL
                AND s.completed_at >= ?2 * 86400000
                AND s.completed_at < ?3 * 86400000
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
                AND cse.exercise_id = ?1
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
        """

    /** `[?1, ?2)` the days. */
    const val VOLUME_BY_WEEK = """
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
            AND s.completed_at >= ?1 * 86400000
            AND s.completed_at < ?2 * 86400000
        GROUP BY week_start
        ORDER BY week_start ASC
        """

    /** `[?1, ?2)` the days. */
    const val VOLUME_BY_MUSCLE = """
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
            AND s.completed_at >= ?1 * 86400000
            AND s.completed_at < ?2 * 86400000
        GROUP BY mg.id, mg.name
        ORDER BY total_volume DESC, mg.name ASC
        """

    /** `[?1, ?2)` the days. */
    const val TRAINING_BY_WEEK = """
        SELECT
            (s.completed_at / 86400000) - (((s.completed_at / 86400000) + 3) % 7) AS week_start,
            COUNT(DISTINCT s.completed_at / 86400000) AS training_days,
            COUNT(*) AS session_count
        FROM workout_session s
        WHERE s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= 0
            AND s.completed_at >= ?1 * 86400000
            AND s.completed_at < ?2 * 86400000
        GROUP BY week_start
        ORDER BY week_start ASC
        """

    /** `[?1, ?2)` the days. */
    const val TRAINING_MILLIS = """
        SELECT CAST(TOTAL(MAX(s.completed_at - s.created_at, 0)) AS INTEGER)
        FROM workout_session s
        WHERE s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
            AND s.completed_at >= ?1 * 86400000
            AND s.completed_at < ?2 * 86400000
        """

    /** `?1` is the exercise. */
    const val SET_COUNT = """
        SELECT COUNT(*) FROM workout_set ws
        INNER JOIN session_exercise se ON ws.session_exercise_id = se.id
        INNER JOIN workout_session s ON s.id = se.session_id
        WHERE se.exercise_id = ?1
            AND ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
            AND s.is_in_progress = 0
            AND s.completed_at IS NOT NULL
        """

    /** Takes nothing. */
    const val TRAINED_EXERCISES = """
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
        """

    /** Takes the session. */
    const val PREVIOUS_SETS = """
        WITH last_slot AS (
            SELECT
                today.exercise_id AS exercise_id,
                (
                    SELECT prev.id
                    FROM session_exercise prev
                    INNER JOIN workout_session s ON s.id = prev.session_id
                    WHERE prev.exercise_id = today.exercise_id
                        AND prev.session_id <> ?1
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
                SELECT DISTINCT exercise_id FROM session_exercise WHERE session_id = ?1
            ) today
        )
        SELECT ws.*, last_slot.exercise_id AS exercise_id
        FROM last_slot
        INNER JOIN workout_set ws ON ws.session_exercise_id = last_slot.slot_id
        WHERE ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
        ORDER BY last_slot.exercise_id ASC, ws.set_number ASC
        """

    /** Takes the exercise, the session left out, and the limit. */
    const val RECENT_SETS = """
        SELECT ws.*
        FROM workout_set ws
        INNER JOIN session_exercise se ON se.id = ws.session_exercise_id
        INNER JOIN workout_session s ON s.id = se.session_id
        WHERE se.id IN (
            SELECT prev.id
            FROM session_exercise prev
            INNER JOIN workout_session ps ON ps.id = prev.session_id
            WHERE prev.exercise_id = ?1
                AND (?2 IS NULL OR prev.session_id <> ?2)
                AND EXISTS (
                    SELECT 1 FROM workout_set pws
                    WHERE pws.session_exercise_id = prev.id
                        AND pws.is_completed = 1
                        AND pws.set_type <> 'WARMUP'
                )
            ORDER BY ps.created_at DESC, prev.position DESC, prev.id DESC
            LIMIT ?3
        )
            AND ws.is_completed = 1
            AND ws.set_type <> 'WARMUP'
        ORDER BY s.created_at DESC, se.position DESC, se.id DESC, ws.set_number ASC
        """

    /** Takes nothing. */
    const val HEADLINES = """
        SELECT * FROM personal_record
        WHERE id IN (
            SELECT (
                SELECT candidate.id FROM personal_record candidate
                WHERE candidate.exercise_id = present.exercise_id
                ORDER BY CASE pr_type
                    WHEN 'MAX_WEIGHT' THEN 0
                    WHEN 'MAX_REPS' THEN 1
                    WHEN 'MAX_DISTANCE' THEN 2
                    WHEN 'BEST_PACE' THEN 3
                    WHEN 'MAX_DURATION' THEN 4
                    WHEN 'MAX_WEIGHTED_HOLD' THEN 5
                    WHEN 'ESTIMATED_1RM' THEN 6
                    WHEN 'MAX_VOLUME' THEN 7 ELSE 8 END ASC,
                    CASE pr_type
                        WHEN 'MAX_REPS' THEN reps
                        WHEN 'ESTIMATED_1RM' THEN estimated_1rm
                        WHEN 'MAX_DISTANCE' THEN distance
                        WHEN 'MAX_DURATION' THEN duration
                        WHEN 'BEST_PACE' THEN -((duration * 1000000000 + distance / 2) / distance)
                        ELSE weight END DESC,
                    candidate.achieved_at DESC,
                    candidate.id DESC
                LIMIT 1
            )
            FROM (SELECT DISTINCT exercise_id FROM personal_record) present
        )
        """

    /** Takes nothing. */
    const val LAST_START_BY_TEMPLATE = """
        SELECT template_id, MAX(created_at) AS last_started FROM workout_session
        WHERE template_id IS NOT NULL
        GROUP BY template_id
        """

    /** Takes nothing. */
    const val FIRST_TRAINING_DAY = """
        SELECT MIN(completed_at / 86400000)
        FROM workout_session
        WHERE is_in_progress = 0 AND completed_at IS NOT NULL AND completed_at >= 0
        """
}

/** Every row of [sql], each column as text. */
fun TitanDatabase.rowsOf(
    sql: String,
    vararg arguments: Any,
): List<List<String?>> =
    query(sql, arguments).use { cursor ->
        List(cursor.count) {
            cursor.moveToNext()
            List(cursor.columnCount, cursor::textOrNull)
        }
    }

private fun Cursor.textOrNull(column: Int): String? = if (isNull(column)) null else getString(column)
