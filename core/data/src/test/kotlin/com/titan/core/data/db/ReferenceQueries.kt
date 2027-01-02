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
