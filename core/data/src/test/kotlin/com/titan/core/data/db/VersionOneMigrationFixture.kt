package com.titan.core.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue

/**
 * A version 1 install with a row in each kind of table the Titans milestone sits beside: the
 * catalogue, seeded and custom exercises, a finished session and its claims, one finished with no
 * calories, a session still running, the progress row, the inventory an egg lives in, and a body
 * measurement.
 *
 * "Preserved" is asserted on **every table the version 1 database had**, compared whole against
 * a dump taken before the upgrade, so a migration that touched a table it had no business in
 * fails here whichever table it was.
 */
internal fun versionOneFixture(): MigrationFixture {
    var before: Map<String, List<List<String?>>> = emptyMap()
    var columns: Map<String, List<String>> = emptyMap()
    var upgradedFrom = 0L
    return MigrationFixture(
        seed = { db ->
            SEED_STATEMENTS.forEach(db::execSQL)
            upgradedFrom = System.currentTimeMillis()
            columns = db.userTables().associateWith { db.columnsOf(it) }
            before = columns.mapValues { (table, names) -> db.dump(table, names) }
        },
        assertPreserved = { db ->
            assertTrue("the fixture seeded nothing", before.values.any { it.isNotEmpty() })
            before.forEach { (table, rows) ->
                assertEquals("$table changed across the upgrade", rows, db.dump(table, columns.getValue(table)))
            }
            db.assertGainedColumnsEmpty()

            // The seeded cardio rows Health Connect has a type for gain theirs, as a fresh install
            // seeds them; a lift, a movement it has no type for, a custom row and a branded machine
            // that only share a seeded name do not.
            assertEquals(
                listOf("RUNNING", null, null, null, null, "RUNNING").map { listOf(it) },
                db.dump("exercise", listOf("workout_activity")),
            )

            // The new table is there, empty, and holds its two rules: an egg that exists, once.
            assertEquals(emptyList<List<String?>>(), db.dump("pet"))
            assertEquals(emptyList<List<String?>>(), db.dump("pet_state"))
            assertEquals(emptyList<List<String?>>(), db.dump("pet_feed"))
            assertEquals(emptyList<List<String?>>(), db.dump("food_seen"))
            // The best streak held, 11 weeks, had already earned the sauna; nothing else was.
            // Stamped with the upgrade, since version 1 kept no record of when it was reached.
            val unlocks = db.dump("pet_unlock", listOf("key", "unlocked_at"))
            assertEquals(listOf("sauna"), unlocks.map { it[0] })
            assertTrue(unlocks.single()[1]!!.toLong() >= upgradedFrom)
            assertEquals(emptyList<List<String?>>(), db.dump("pet_loadout"))
            assertEquals(emptyList<List<String?>>(), db.dump("pet_backdrop"))
            // Level 8 and the one achievement were paid by version 2's unlocks: each is claimed,
            // dropping nothing and seen, so the next drop step does not roll them again.
            val claims = db.dump("unlock_drop", listOf("event", "item_key", "seen"))
            assertEquals(
                (2..8).map { listOf("level:$it", null, "1") } + listOf(listOf("achievement:first_workout", null, "1")),
                claims,
            )
            assertEquals(emptyList<List<String?>>(), db.dump("health_connect_body_import"))
            assertEquals(emptyList<List<String?>>(), db.dump("deleted_health_connect_session"))
            db.execSQL("PRAGMA foreign_keys = ON")
            db.execSQL(PET_INSERT, arrayOf<Any>(1))
            db.execSQL("INSERT INTO pet_state (pet_id, fuel, updated_at) VALUES (1, 80, 3000)")
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO pet_state (pet_id, fuel, updated_at) VALUES (404, 80, 0)")
            }
            assertThrows(SQLiteConstraintException::class.java) { db.execSQL(PET_INSERT, arrayOf<Any>(1)) }
            assertThrows(SQLiteConstraintException::class.java) { db.execSQL(PET_INSERT, arrayOf<Any>(99)) }

            // Every session finished before the pet existed has its claim spent, so no later
            // re-entry bills a pet for it; the one still running is left to pay when it finishes.
            assertEquals(listOf(listOf<String?>("1"), listOf<String?>("3")), db.dump("session_pet_claim"))

            // The pet claim fences a session that exists, and goes with it.
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO session_pet_claim (session_id) VALUES (404)")
            }
            db.execSQL("DELETE FROM session_xp_claim")
            db.execSQL("DELETE FROM session_loot_claim")
            db.execSQL("DELETE FROM workout_session WHERE id = 1")
            assertEquals(listOf(listOf<String?>("3")), db.dump("session_pet_claim"))
        },
    )
}

private val SEED_STATEMENTS = listOf(
    "INSERT INTO muscle_group (id, name, icon) VALUES (1, 'CHEST', NULL)",
    "INSERT INTO tag (id, name, color, is_system) VALUES (1, 'PUSH', '#ff0000', 1)",
    "INSERT INTO exercise (id, name, exercise_type, discipline, equipment_type, machine_brand, is_custom) " +
        "VALUES (1, 'Running, Treadmill', 'ENDURANCE', 'CARDIO', 'MACHINE', NULL, 0), " +
        "(2, 'Bench Press', 'STRENGTH', 'POWERLIFTING', 'BARBELL', NULL, 0), " +
        "(3, 'Rowing, Stationary', 'ENDURANCE', 'CARDIO', 'MACHINE', NULL, 1), " +
        "(4, 'Stairmaster', 'ENDURANCE', 'CARDIO', 'MACHINE', 'Life Fitness', 0), " +
        "(5, 'Prowler Sprint', 'ENDURANCE', 'CARDIO', 'OTHER', NULL, 0), " +
        "(6, 'Trail Running/Walking', 'ENDURANCE', 'CARDIO', 'OTHER', NULL, 0)",
    "INSERT INTO workout_session " +
        "(id, template_id, name, completed_at, is_in_progress, last_active_at, notes, calories, created_at, " +
        "updated_at) " +
        "VALUES (1, NULL, 'Push day', 2000, 0, 2000, NULL, 320, 1000, 2000), " +
        "(2, NULL, NULL, NULL, 1, 3000, NULL, NULL, 3000, 3000), " +
        "(3, NULL, 'Legs', 2600, 0, 2600, NULL, NULL, 2100, 2600)",
    "INSERT INTO session_xp_claim (session_id) VALUES (1)",
    "INSERT INTO session_loot_claim (session_id) VALUES (1)",
    "INSERT INTO user_progress " +
        "(id, total_xp, current_level, current_streak, longest_streak, last_counted_at, week_sessions, " +
        "week_goal_met, protection_remaining, protection_period, protection_consumed_at) " +
        "VALUES (1, 4200, 8, 3, 11, 2000, 2, 0, 1, '2026-09', NULL)",
    "INSERT INTO achievement (achievement_id, unlocked_at) VALUES ('first_workout', 2000)",
    "INSERT INTO quest_completion (quest_id, period_start, completed_at) VALUES ('weekly_volume', 1000, 2000)",
    "INSERT INTO collected_item (id, collectible_id, source, acquired_at) " +
        "VALUES (1, 'pet_egg', 'session_finished', 2000), (2, 'chalk_block', 'session_finished', 2000)",
    "INSERT INTO body_measurement (id, weight, body_fat, notes, created_at, updated_at) " +
        "VALUES (1, 82500000, 180, 'morning', 1500, 1500)",
)

private const val PET_INSERT =
    "INSERT INTO pet (species_id, hatched_from_item_id, hatched_at, xp, strength, endurance, mobility, is_active) " +
        "VALUES ('iron_cub', ?, 3000, 0, 0, 0, 0, 1)"

/** Every table the app owns in this database, by name. */
internal fun SupportSQLiteDatabase.userTables(): List<String> =
    query(
        "SELECT name FROM sqlite_master WHERE type = 'table' " +
            "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table') ORDER BY name",
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

/** The columns [table] has, in declaration order. */
internal fun SupportSQLiteDatabase.columnsOf(table: String): List<String> =
    query("PRAGMA table_info(`$table`)").use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name"))) }
    }

/**
 * The columns version 1 tables gained, null (or, for the flag, 0) on every row they already held —
 * but for the calories' source of a finished session without a figure.
 *
 * The finished session's calories were stored before anything said where a figure came from, so
 * they are kept and their source is unknown: not claimed as an estimate. The finished session with
 * none may have had its figure cleared by the user, which version 1 left no trace of, so it is
 * marked as cleared, and a figure read from Health Connect stays out of it. The session still
 * running has nothing to clear yet. No session has a heart rate: version 1 never read one. Every
 * session reads as logged here: version 1 never recorded which came from another app's file.
 */
private fun SupportSQLiteDatabase.assertGainedColumnsEmpty() {
    assertEquals(listOf(listOf<String?>(null), listOf<String?>(null)), dump("collected_item", listOf("session_id")))
    assertEquals(
        listOf(
            listOf<String?>(null, null, "320", null, null, null, "0"),
            List<String?>(6) { null } + "0",
            listOf<String?>(null, null, null, "USER", null, null, "0"),
        ),
        dump(
            "workout_session",
            listOf(
                "health_connect_id",
                "health_connect_activity",
                "calories",
                "calories_source",
                "heart_rate_avg",
                "heart_rate_max",
                "imported_from_file",
            ),
        ),
    )
    assertEquals(listOf(listOf<String?>("0")), dump("body_measurement", listOf("from_health_connect")))
}

/** Every row of [table], in rowid order, each as the values of [columns] (all of them by default). */
internal fun SupportSQLiteDatabase.dump(
    table: String,
    columns: List<String>? = null,
): List<List<String?>> =
    query("SELECT ${columns?.joinToString { "`$it`" } ?: "*"} FROM `$table` ORDER BY rowid").use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add((0 until cursor.columnCount).map { if (cursor.isNull(it)) null else cursor.getString(it) })
            }
        }
    }
