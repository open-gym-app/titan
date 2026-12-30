package com.titan.core.data.db

import org.junit.Assert.assertEquals

/**
 * A version 4 install holding a history: two sessions finished in one week, one in progress, and one finished before
 * the weeks the rollup holds.
 */
internal fun versionFourFixture(): MigrationFixture {
    var before: Map<String, List<List<String?>>> = emptyMap()
    var columns: Map<String, List<String>> = emptyMap()
    return MigrationFixture(
        seed = { db ->
            db.execSQL(
                "INSERT INTO exercise (id, name, exercise_type) VALUES (1, 'Bench Press', 'STRENGTH')",
            )
            db.execSQL(
                "INSERT INTO workout_session (id, completed_at, is_in_progress, last_active_at, created_at, updated_at) " +
                    "VALUES (1, 864000000, 0, 0, 863000000, 0), (2, 777600000, 0, 0, 777200000, 0), " +
                    "(3, NULL, 1, 0, 950000000, 0), (4, 5000, 0, 0, 1000, 0)",
            )
            db.execSQL(
                "INSERT INTO session_exercise (id, session_id, exercise_id, position, created_at, updated_at) " +
                    "VALUES (1, 1, 1, 0, 0, 0), (2, 2, 1, 0, 0, 0), (3, 3, 1, 0, 0, 0), (4, 4, 1, 0, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO workout_set (session_exercise_id, set_number, reps, weight, set_type, completed_at, " +
                    "is_completed, created_at, updated_at) VALUES (1, 1, 5, 101, 'NORMAL', 0, 1, 0, 0), " +
                    "(2, 1, 5, 7, 'WARMUP', 0, 1, 0, 0), (3, 1, 5, 100, 'NORMAL', 0, 1, 0, 0), " +
                    "(4, 1, 5, 100, 'NORMAL', 0, 1, 0, 0)",
            )
            columns = db.userTables().associateWith { db.columnsOf(it) }
            before = columns.mapValues { (table, names) -> db.dump(table, names) }
        },
        assertPreserved = { db ->
            before.forEach { (table, rows) ->
                assertEquals("$table changed across the upgrade", rows, db.dump(table, columns.getValue(table)))
            }
            assertEquals(
                listOf(listOf<String?>("1", "540", "2", "2", "1400000")),
                db.dump("training_week", db.columnsOf("training_week")),
            )
            assertEquals(
                listOf("1", "65536", "131072").map { listOf<String?>(it, "1", "2", "1", "540", "269", "864000000") },
                db.dump("exercise_span", db.columnsOf("exercise_span")),
            )
        },
    )
}
