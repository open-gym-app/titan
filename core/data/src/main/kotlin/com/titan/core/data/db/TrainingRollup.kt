package com.titan.core.data.db

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Keeps `training_week` and `exercise_span` equal to what the finished sessions add up to, whatever writes them.
 * Triggers on the history recompute the week a write touches, in the write's own transaction.
 *
 * Proof: `stats/rollup-follows-the-history`.
 */
object TrainingRollup {

    private const val VOLUME = "COALESCE(ws.weight, 0) * COALESCE(ws.reps, 0)"

    /** Joined in this order so that a week is read through the index on `completed_at`. */
    private const val COMPLETED_SETS =
        "FROM workout_session s CROSS JOIN session_exercise se ON se.session_id = s.id " +
            "CROSS JOIN workout_set ws ON ws.session_exercise_id = se.id " +
            "WHERE +s.is_in_progress = 0 AND ws.is_completed = 1"

    private const val SET_FIGURES =
        "COUNT(*), SUM(ws.set_type <> 'WARMUP'), CAST(TOTAL($VOLUME) AS INTEGER), " +
            "CAST(TOTAL(($VOLUME) / 2) AS INTEGER), MAX(CASE WHEN ws.set_type <> 'WARMUP' THEN s.completed_at END)"

    private const val SPAN_FIGURES =
        "SUM(set_count), SUM(working_set_count), CAST(TOTAL(volume) AS INTEGER), " +
            "CAST(TOTAL(halved_volume) AS INTEGER), MAX(last_finished_at)"

    private const val SESSION_FIGURES =
        "COUNT(DISTINCT s.completed_at / 86400000), COUNT(*), " +
            "CAST(TOTAL(MAX(s.completed_at - s.created_at, 0)) AS INTEGER)"

    private const val IN_NEW_WEEK =
        "s.completed_at >= NEW.week * ${WeekSpans.WEEK_MILLIS} - ${WeekSpans.EPOCH_OFFSET_MILLIS} " +
            "AND s.completed_at < (NEW.week + 1) * ${WeekSpans.WEEK_MILLIS} - ${WeekSpans.EPOCH_OFFSET_MILLIS}"

    private const val IN_ANY_WEEK =
        "s.completed_at >= ${WeekSpans.FIRST_MILLIS} AND s.completed_at < ${WeekSpans.END_MILLIS}"

    private const val LEVEL_ONE = WeekSpans.LEVEL_STRIDE
    private const val LEVEL_TWO = 2 * WeekSpans.LEVEL_STRIDE

    /** Inserting a week here recomputes it, and the spans above it. */
    private const val REFRESH = "training_week_refresh"
    private const val REFRESHED = "training_week_refreshed"

    /** The weeks touched while recomputing is postponed, and the trigger that notes them. */
    private const val TOUCHED = "training_week_touched"
    private const val NOTED = "training_week_noted"

    /** [rebuild] is the faster one from about one week touched in this many. */
    private const val REBUILD_SHARE = 4

    private val TRIGGERS: Map<String, String> = mapOf(
        REFRESHED to """
            INSTEAD OF INSERT ON $REFRESH
            WHEN NEW.week >= ${WeekSpans.FIRST_WEEK} AND NEW.week < ${WeekSpans.END_WEEK}
            BEGIN
                DELETE FROM training_week WHERE week = NEW.week;
                INSERT INTO training_week (week, volume, training_days, session_count, training_millis)
                    SELECT NEW.week,
                        (SELECT CASE WHEN COUNT(*) > 0 THEN CAST(TOTAL($VOLUME) AS INTEGER) END
                            $COMPLETED_SETS AND $IN_NEW_WEEK),
                        $SESSION_FIGURES
                    FROM workout_session s WHERE +s.is_in_progress = 0 AND $IN_NEW_WEEK
                    GROUP BY NEW.week;
                DELETE FROM exercise_span WHERE span = NEW.week;
                INSERT INTO exercise_span
                    SELECT NEW.week, se.exercise_id, $SET_FIGURES $COMPLETED_SETS AND $IN_NEW_WEEK
                    GROUP BY se.exercise_id;
                ${refreshSpan("$LEVEL_ONE + NEW.week / 16", "NEW.week / 16 * 16")}
                ${refreshSpan("$LEVEL_TWO + NEW.week / 256", "$LEVEL_ONE + NEW.week / 256 * 16")}
            END
        """,
        "training_rollup_session_insert" to
            "AFTER INSERT ON workout_session WHEN ${finished("NEW")} BEGIN ${refresh("NEW.completed_at")} END",
        "training_rollup_session_delete" to
            "AFTER DELETE ON workout_session WHEN ${finished("OLD")} BEGIN ${refresh("OLD.completed_at")} END",
        "training_rollup_session_update" to """
            AFTER UPDATE OF id, is_in_progress, completed_at, created_at ON workout_session
            WHEN OLD.id IS NOT NEW.id OR OLD.is_in_progress IS NOT NEW.is_in_progress
                OR OLD.completed_at IS NOT NEW.completed_at OR OLD.created_at IS NOT NEW.created_at
            BEGIN
                ${refresh("OLD.completed_at", "OLD.is_in_progress = 0 AND OLD.completed_at IS NOT NULL")}
                ${refresh("NEW.completed_at", "NEW.is_in_progress = 0 AND NEW.completed_at IS NOT NULL")}
            END
        """,
        "training_rollup_exercise_insert" to
            "AFTER INSERT ON session_exercise BEGIN ${refreshSession("NEW.session_id")} END",
        "training_rollup_exercise_delete" to
            "AFTER DELETE ON session_exercise BEGIN ${refreshSession("OLD.session_id")} END",
        "training_rollup_exercise_update" to """
            AFTER UPDATE OF id, session_id, exercise_id ON session_exercise
            WHEN OLD.id IS NOT NEW.id OR OLD.session_id IS NOT NEW.session_id OR OLD.exercise_id IS NOT NEW.exercise_id
            BEGIN ${refreshSession("OLD.session_id")} ${refreshSession("NEW.session_id")} END
        """,
        "training_rollup_set_insert" to
            "AFTER INSERT ON workout_set BEGIN ${refreshSessionOf("NEW.session_exercise_id")} END",
        "training_rollup_set_delete" to
            "AFTER DELETE ON workout_set BEGIN ${refreshSessionOf("OLD.session_exercise_id")} END",
        "training_rollup_set_update" to """
            AFTER UPDATE OF session_exercise_id, weight, reps, is_completed, set_type ON workout_set
            WHEN OLD.session_exercise_id IS NOT NEW.session_exercise_id OR OLD.weight IS NOT NEW.weight
                OR OLD.reps IS NOT NEW.reps OR OLD.is_completed IS NOT NEW.is_completed
                OR OLD.set_type IS NOT NEW.set_type
            BEGIN
                ${refreshSessionOf("OLD.session_exercise_id")}
                ${refreshSessionOf("NEW.session_exercise_id")}
            END
        """,
    )

    /** Creates the triggers. */
    fun install(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE VIEW IF NOT EXISTS $REFRESH AS SELECT week FROM training_week")
        TRIGGERS.forEach { (name, body) -> db.execSQL("CREATE TRIGGER IF NOT EXISTS $name $body") }
    }

    /** Computes both tables from the whole history. */
    fun rebuild(db: SupportSQLiteDatabase) {
        db.execSQL("DELETE FROM training_week")
        db.execSQL("DELETE FROM exercise_span")
        db.execSQL(
            "INSERT INTO exercise_span SELECT ${weekOf("s.completed_at")} AS week, se.exercise_id, $SET_FIGURES " +
                "$COMPLETED_SETS AND $IN_ANY_WEEK GROUP BY week, se.exercise_id",
        )
        db.execSQL(
            "INSERT INTO training_week (week, volume, training_days, session_count, training_millis) " +
                "SELECT ${weekOf("s.completed_at")} AS finished_week, " +
                "(SELECT CASE WHEN COUNT(*) > 0 THEN CAST(TOTAL(volume) AS INTEGER) END FROM exercise_span " +
                "WHERE span = ${weekOf("s.completed_at")}), $SESSION_FIGURES " +
                "FROM workout_session s WHERE +s.is_in_progress = 0 AND $IN_ANY_WEEK GROUP BY finished_week",
        )
        db.execSQL(
            "INSERT INTO exercise_span SELECT $LEVEL_ONE + span / 16 AS block, exercise_id, $SPAN_FIGURES " +
                "FROM exercise_span WHERE span < $LEVEL_ONE GROUP BY block, exercise_id",
        )
        db.execSQL(
            "INSERT INTO exercise_span SELECT $LEVEL_TWO + (span - $LEVEL_ONE) / 16 AS block, exercise_id, " +
                "$SPAN_FIGURES FROM exercise_span WHERE span >= $LEVEL_ONE AND span < $LEVEL_TWO " +
                "GROUP BY block, exercise_id",
        )
    }

    /** Until [catchUp], a write notes the weeks it touches and recomputes none. */
    fun postpone(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TEMP TABLE $TOUCHED (week INTEGER PRIMARY KEY)")
        db.execSQL("DROP TRIGGER $REFRESHED")
        db.execSQL(
            "CREATE TEMP TRIGGER $NOTED INSTEAD OF INSERT ON main.$REFRESH " +
                "WHEN NOT EXISTS (SELECT 1 FROM $TOUCHED WHERE week = NEW.week) " +
                "BEGIN INSERT INTO $TOUCHED VALUES (NEW.week); END",
        )
    }

    /** Recomputes the weeks touched since [postpone], or every week when they are a large part of the history. */
    fun catchUp(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER $NOTED")
        install(db)
        val few = db.query(
            "SELECT (SELECT COUNT(*) FROM $TOUCHED) * $REBUILD_SHARE < (SELECT COUNT(*) FROM training_week)",
        ).use { it.moveToFirst() && it.getInt(0) == 1 }
        if (few) db.execSQL("INSERT INTO $REFRESH (week) SELECT week FROM $TOUCHED") else rebuild(db)
        db.execSQL("DROP TABLE $TOUCHED")
    }

    /** Drops the triggers. */
    fun suspend(db: SupportSQLiteDatabase) = TRIGGERS.keys.forEach { db.execSQL("DROP TRIGGER IF EXISTS $it") }

    private fun weekOf(millis: String): String =
        "($millis + ${WeekSpans.EPOCH_OFFSET_MILLIS}) / ${WeekSpans.WEEK_MILLIS}"

    private fun finished(row: String): String = "$row.is_in_progress = 0 AND $row.completed_at IS NOT NULL"

    /** Recomputes the week holding [millis], where the rollup holds it and [condition] is met. */
    private fun refresh(
        millis: String,
        condition: String = "1",
    ): String =
        "INSERT INTO $REFRESH (week) SELECT ${weekOf(millis)} WHERE $condition " +
            "AND $millis >= ${WeekSpans.FIRST_MILLIS} AND $millis < ${WeekSpans.END_MILLIS};"

    /** Recomputes the week [sessionId] finished in, if it has. */
    private fun refreshSession(sessionId: String): String =
        "INSERT INTO $REFRESH (week) SELECT ${weekOf("s.completed_at")} FROM workout_session s " +
            "WHERE s.id = $sessionId AND s.is_in_progress = 0 AND $IN_ANY_WEEK;"

    /** Recomputes the week the session of [sessionExerciseId] finished in, if it has. */
    private fun refreshSessionOf(sessionExerciseId: String): String =
        "INSERT INTO $REFRESH (week) SELECT ${weekOf("s.completed_at")} FROM session_exercise se " +
            "CROSS JOIN workout_session s ON s.id = se.session_id " +
            "WHERE se.id = $sessionExerciseId AND s.is_in_progress = 0 AND $IN_ANY_WEEK;"

    /** Adds the 16 spans from [firstPart] up into [span]. */
    private fun refreshSpan(
        span: String,
        firstPart: String,
    ): String =
        """
            DELETE FROM exercise_span WHERE span = $span;
            INSERT INTO exercise_span SELECT $span, exercise_id, $SPAN_FIGURES FROM exercise_span
                WHERE span >= $firstPart AND span < $firstPart + 16 GROUP BY exercise_id;
        """
}

/**
 * Runs [block] in a transaction with the rollup's triggers off, then recomputes the rollup once. For writes of many
 * finished sessions; [block] must not read the rollup.
 */
suspend fun <T> TitanDatabase.withRollupDeferred(block: suspend () -> T): T =
    withTransaction {
        val db = openHelper.writableDatabase
        TrainingRollup.suspend(db)
        val result = block()
        TrainingRollup.rebuild(db)
        TrainingRollup.install(db)
        result
    }

/**
 * Runs [block] in a transaction, then recomputes the weeks of the rollup it touched once each. For writes of finished
 * sessions that may be few beside the history; [block] must not read the rollup.
 */
suspend fun <T> TitanDatabase.withRollupPostponed(block: suspend () -> T): T =
    withTransaction {
        val db = openHelper.writableDatabase
        TrainingRollup.postpone(db)
        val result = block()
        TrainingRollup.catchUp(db)
        result
    }
