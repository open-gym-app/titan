package com.titan.core.data.db

import org.junit.Assert.assertEquals

/** A version 5 install holding a template, a session started from it, and the records it set. */
internal fun versionFiveFixture(): MigrationFixture {
    var before: Map<String, List<List<String?>>> = emptyMap()
    return MigrationFixture(
        seed = { db ->
            db.execSQL("INSERT INTO exercise (id, name, exercise_type) VALUES (1, 'Bench Press', 'STRENGTH')")
            db.execSQL("INSERT INTO workout_template (id, name) VALUES (1, 'Push')")
            db.execSQL(
                "INSERT INTO workout_session (id, template_id, completed_at, is_in_progress, last_active_at, " +
                    "created_at, updated_at) VALUES (1, 1, 864000000, 0, 0, 863000000, 0)",
            )
            db.execSQL(
                "INSERT INTO session_exercise (id, session_id, exercise_id, position, created_at, updated_at) " +
                    "VALUES (1, 1, 1, 0, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO workout_set (id, session_exercise_id, set_number, reps, weight, set_type, completed_at, " +
                    "is_completed, created_at, updated_at) VALUES (1, 1, 1, 5, 100, 'NORMAL', 0, 1, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO personal_record (exercise_id, workout_set_id, pr_type, weight, achieved_at) " +
                    "VALUES (1, 1, 'MAX_WEIGHT', 100, 7), (1, 1, 'MAX_VOLUME', 500, 7)",
            )
            before = db.userTables().associateWith { db.dump(it, db.columnsOf(it)) }
        },
        assertPreserved = { db ->
            before.forEach { (table, rows) ->
                assertEquals("$table changed across the upgrade", rows, db.dump(table, db.columnsOf(table)))
            }
        },
    )
}
