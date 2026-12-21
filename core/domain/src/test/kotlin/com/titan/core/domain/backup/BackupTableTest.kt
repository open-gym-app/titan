package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.BackupTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The insert order is a schema fact, and this is what holds it to one. */
class BackupTableTest {

    @Test
    fun `every parent is declared before the child that points at it`() {
        val position = BackupTable.entries.withIndex().associate { (index, table) -> table to index }

        FOREIGN_KEYS.forEach { (child, parent) ->
            assertTrue(
                "${child.tableName} points at ${parent.tableName}, so ${parent.tableName} must be inserted first",
                position.getValue(parent) < position.getValue(child),
            )
        }
    }

    @Test
    fun `every child is deleted before the parent that would restrict it`() {
        val position = BackupTable.DELETE_ORDER.withIndex().associate { (index, table) -> table to index }

        FOREIGN_KEYS.forEach { (child, parent) ->
            assertTrue(
                "${child.tableName} points at ${parent.tableName}, so ${child.tableName} must be deleted first",
                position.getValue(child) < position.getValue(parent),
            )
        }
    }

    @Test
    fun `the delete order is the insert order reversed, and covers every table`() {
        assertEquals(BackupTable.entries.reversed(), BackupTable.DELETE_ORDER)
        assertEquals(BackupTable.entries.size, BackupTable.DELETE_ORDER.toSet().size)
    }

    @Test
    fun `no two tables share a name`() {
        assertEquals(BackupTable.entries.size, BackupTable.entries.map { it.tableName }.toSet().size)
    }

    @Test
    fun `every table name is a lower snake case identifier`() {
        BackupTable.entries.forEach { table ->
            assertTrue("${table.tableName} is not a plain identifier", table.tableName.matches(IDENTIFIER))
        }
    }

    @Test
    fun `every constant is named after its table`() {
        BackupTable.entries.forEach { table ->
            assertEquals(table.name, table.tableName.uppercase())
        }
    }

    private companion object {

        val IDENTIFIER = Regex("[a-z]+(_[a-z0-9]+)*")

        /** Every foreign key docs/PERSISTENCE.md's referential-actions table lists, as child-to-parent pairs. */
        val FOREIGN_KEYS = listOf(
            BackupTable.EXERCISE_MUSCLE_GROUP to BackupTable.EXERCISE,
            BackupTable.EXERCISE_MUSCLE_GROUP to BackupTable.MUSCLE_GROUP,
            BackupTable.EXERCISE_TAG to BackupTable.EXERCISE,
            BackupTable.EXERCISE_TAG to BackupTable.TAG,
            BackupTable.TEMPLATE_EXERCISE to BackupTable.WORKOUT_TEMPLATE,
            BackupTable.TEMPLATE_EXERCISE to BackupTable.EXERCISE,
            BackupTable.TEMPLATE_SET to BackupTable.TEMPLATE_EXERCISE,
            BackupTable.WORKOUT_SESSION to BackupTable.WORKOUT_TEMPLATE,
            BackupTable.SESSION_EXERCISE to BackupTable.WORKOUT_SESSION,
            BackupTable.SESSION_EXERCISE to BackupTable.EXERCISE,
            BackupTable.SESSION_EXERCISE to BackupTable.TEMPLATE_EXERCISE,
            BackupTable.WORKOUT_SET to BackupTable.SESSION_EXERCISE,
            BackupTable.PERSONAL_RECORD to BackupTable.EXERCISE,
            BackupTable.PERSONAL_RECORD to BackupTable.WORKOUT_SET,
            BackupTable.SESSION_XP_CLAIM to BackupTable.WORKOUT_SESSION,
            BackupTable.SESSION_LOOT_CLAIM to BackupTable.WORKOUT_SESSION,
            BackupTable.SESSION_PET_CLAIM to BackupTable.WORKOUT_SESSION,
            BackupTable.COLLECTED_ITEM to BackupTable.WORKOUT_SESSION,
            BackupTable.PET to BackupTable.COLLECTED_ITEM,
            BackupTable.PET_STATE to BackupTable.PET,
            BackupTable.PET_LOADOUT to BackupTable.PET,
            BackupTable.PET_FEED to BackupTable.COLLECTED_ITEM,
            BackupTable.PET_FEED to BackupTable.PET,
        )
    }
}
