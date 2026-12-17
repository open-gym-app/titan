package com.titan.core.data.db

import android.database.sqlite.SQLiteConstraintException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue

/**
 * A version 2 install with titans: two pets, one fed and one not, the drops they hatched from and
 * ate, an earned habitat, gear worn in every version 2 slot, homes, a level and an achievement.
 *
 * "Preserved" is asserted on **every table but the two version 3 changes**, compared whole against
 * a dump taken before the upgrade. Those two are asserted row by row: `pet_state` keeps each pet's
 * fuel, now a checkpoint one millisecond after the moment it described, and `pet_loadout` moves
 * onto the body, its homes becoming `pet_backdrop` rows. The new `unlock_drop` holds a claim for
 * each level-up and achievement version 2 had already paid.
 */
internal fun versionTwoFixture(): MigrationFixture {
    var before: Map<String, List<List<String?>>> = emptyMap()
    var columns: Map<String, List<String>> = emptyMap()
    return MigrationFixture(
        seed = { db ->
            SEED_STATEMENTS.forEach(db::execSQL)
            columns = db.userTables().associateWith { db.columnsOf(it) } - CHANGED_TABLES
            before = columns.mapValues { (table, names) -> db.dump(table, names) }
        },
        assertPreserved = { db ->
            assertTrue("the fixture seeded nothing", before.values.any { it.isNotEmpty() })
            before.forEach { (table, rows) ->
                assertEquals("$table changed across the upgrade", rows, db.dump(table, columns.getValue(table)))
            }

            assertEquals(listOf("pet_id", "fuel", "updated_at"), db.columnsOf("pet_state"))
            // Fuel kept and pulled into range; the moment one past the meal the row already counts.
            assertEquals(
                listOf(listOf("1", "62", "5001"), listOf("2", "100", "4001")),
                db.dump("pet_state"),
            )
            // Face is eyes; chest is neck, but pet 2's scarf already held its neck and keeps it.
            assertEquals(
                listOf(
                    listOf("1", "eyes", "shades"),
                    listOf("1", "head", "headband"),
                    listOf("1", "neck", "medal"),
                    listOf("2", "back", "cape"),
                    listOf("2", "neck", "scarf"),
                ),
                db.dump("pet_loadout", listOf("pet_id", "slot", "gear")).sortedBy { it[0] + it[1] },
            )
            // Every unlock held was earned before drops, and was on show: no origin, seen as of its unlock.
            assertEquals(
                listOf(listOf("chalk", "2500", null, "2500"), listOf("sauna", "2500", null, "2500")),
                db.dump("pet_unlock", listOf("key", "unlocked_at", "origin", "seen_at")).sortedBy { it[0] },
            )
            assertEquals(
                listOf(listOf("1", "sauna"), listOf("2", "pool")),
                db.dump("pet_backdrop", listOf("pet_id", "habitat")),
            )
            assertEquals(
                listOf(
                    listOf("level:2", null, "1"),
                    listOf("level:3", null, "1"),
                    listOf("achievement:first_workout", null, "1"),
                ),
                db.dump("unlock_drop", listOf("event", "item_key", "seen")),
            )

            // The rebuilt table still goes with its pet, and still names one that exists.
            db.execSQL("PRAGMA foreign_keys = ON")
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO pet_state (pet_id, fuel, updated_at) VALUES (404, 80, 0)")
            }
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO pet_backdrop (pet_id, habitat) VALUES (404, 'pool')")
            }
            db.execSQL("DELETE FROM pet_loadout WHERE pet_id = 2")
            db.execSQL("DELETE FROM pet WHERE id = 2")
            assertEquals(listOf(listOf<String?>("1")), db.dump("pet_state", listOf("pet_id")))
            assertEquals(listOf(listOf<String?>("1")), db.dump("pet_backdrop", listOf("pet_id")))
        },
    )
}

private val CHANGED_TABLES = setOf("pet_state", "pet_loadout", "pet_unlock")

private val SEED_STATEMENTS = listOf(
    "INSERT INTO collected_item (id, collectible_id, source, acquired_at, session_id) " +
        "VALUES (1, 'pet_egg', 'session_finished', 2000, NULL), (2, 'pet_egg', 'session_finished', 2000, NULL), " +
        "(3, 'steak', 'session_finished', 2000, NULL), (4, 'rice', 'session_finished', 2000, NULL)",
    "INSERT INTO pet (id, species_id, hatched_from_item_id, hatched_at, xp, strength, endurance, mobility, " +
        "nickname, is_active, released_at) VALUES (1, 'iron_cub', 1, 3000, 120, 4, 2, 1, 'Brick', 1, NULL), " +
        "(2, 'chalk_sprite', 2, 4000, 0, 0, 0, 0, NULL, 0, NULL)",
    // Pet 1 was fed at 5000, in the same instant its row was written; pet 2's row holds a hand-edited fuel.
    "INSERT INTO pet_state (pet_id, fuel, energy, spirit, activity, activity_started_at, activity_ends_at, " +
        "resume_activity, updated_at) VALUES (1, 62, 40, 70, 'eat', 5000, 125000, 'train', 5000), " +
        "(2, 140, 100, 60, 'idle', 4000, 604000, NULL, 4000)",
    "INSERT INTO pet_feed (collected_item_id, pet_id, fed_at) VALUES (3, 1, 5000)",
    "INSERT INTO food_seen (collectible_id, seen_up_to) VALUES ('steak', 3)",
    "INSERT INTO pet_unlock (key, unlocked_at) VALUES ('sauna', 2500), ('chalk', 2500)",
    "INSERT INTO pet_loadout (pet_id, slot, gear) VALUES (1, 'head', 'headband'), (1, 'home', 'sauna'), " +
        "(1, 'face', 'shades'), (1, 'chest', 'medal'), (2, 'home', 'pool'), (2, 'neck', 'scarf'), " +
        "(2, 'chest', 'medal'), (2, 'back', 'cape')",
    "INSERT INTO user_progress " +
        "(id, total_xp, current_level, current_streak, longest_streak, last_counted_at, week_sessions, " +
        "week_goal_met, protection_remaining, protection_period, protection_consumed_at) " +
        "VALUES (1, 900, 3, 1, 2, 2000, 1, 0, 1, '2026-09', NULL)",
    "INSERT INTO achievement (achievement_id, unlocked_at) VALUES ('first_workout', 2000)",
)
