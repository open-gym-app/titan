package com.titan.core.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * A version 3 install holding a titan: one grown well past the adult stage, wearing gear on its head and eyes before
 * the summit, and one fresh out of the egg, beside the eggs they hatched from and the drops that paid for the gear, one
 * of them already opened in the inventory.
 */
internal fun versionThreeFixture(): MigrationFixture {
    var before: Map<String, List<List<String?>>> = emptyMap()
    var columns: Map<String, List<String>> = emptyMap()
    return MigrationFixture(
        seed = { db ->
            db.execSQL(
                "INSERT INTO collected_item (id, collectible_id, source, acquired_at) " +
                    "VALUES (1, 'pet_egg', 'session_finished', 2000), (2, 'pet_egg', 'session_finished', 2000)",
            )
            db.execSQL(
                "INSERT INTO pet (id, species_id, hatched_from_item_id, hatched_at, xp, strength, endurance, " +
                    "mobility, nickname, is_active, released_at) VALUES " +
                    "(1, 'kettle_ram', 1, 3000, 90000, 40, 3, 1, 'Brick', 1, NULL), " +
                    "(2, 'iron_cub', 2, 4000, 0, 0, 0, 0, NULL, 0, NULL)",
            )
            db.execSQL(
                "INSERT INTO pet_unlock (key, unlocked_at, origin, seen_at) VALUES " +
                    "('shades', 2500, 'level:2', 2700), ('summit', 2600, 'level:4', NULL)",
            )
            db.execSQL(
                "INSERT INTO unlock_drop (event, item_key, rolled_at, seen) VALUES " +
                    "('level:2', 'shades', 2500, 1), ('level:3', NULL, 2550, 1), ('level:4', 'summit', 2600, 0)",
            )
            db.execSQL(
                "INSERT INTO pet_loadout (pet_id, slot, gear) VALUES (1, 'head', 'crown'), (1, 'eyes', 'shades')",
            )
            db.execSQL("INSERT INTO pet_backdrop (pet_id, habitat) VALUES (1, 'summit')")
            columns = db.userTables().associateWith { db.columnsOf(it) }
            before = columns.mapValues { (table, names) -> db.dump(table, names) }
        },
        assertPreserved = { db ->
            listOf("pet", "pet_unlock", "pet_loadout", "pet_backdrop", "unlock_drop").forEach {
                assertTrue("the fixture seeded no $it", before.getValue(it).isNotEmpty())
            }
            before.forEach { (table, rows) ->
                assertEquals("$table changed across the upgrade", rows, db.dump(table, columns.getValue(table)))
            }
            assertEquals(
                listOf(listOf(null, "0", "kettle_ram.juvenile"), listOf<String?>(null, "0", null)),
                db.dump("pet", listOf("branch", "steadfast", "form_seen")),
            )
        },
    )
}
