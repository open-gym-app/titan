package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetStateRow
import com.titan.core.domain.backup.model.SessionPetClaimRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaUpgradeTest {

    @Test
    fun `a document at this version is returned as it is`() {
        val document = sampleDocument()

        assertSame(document, SchemaUpgrade.toCurrent(document))
    }

    @Test
    fun `a version 1 document keeps every row it held and gains the version stamp`() {
        val versionOne = sampleDocument().copy(
            schemaVersion = 1,
            sessionPetClaim = emptyList(),
            pet = emptyList(),
            petState = emptyList(),
            petLoadout = emptyList(),
            petFeed = emptyList(),
            foodSeen = emptyList(),
            petUnlock = emptyList(),
            deletedHealthConnectSession = emptyList(),
        )

        val upgraded = SchemaUpgrade.toCurrent(versionOne)

        assertEquals(
            versionOne.copy(schemaVersion = ExportDocument.SCHEMA_VERSION, sessionPetClaim = upgraded.sessionPetClaim),
            upgraded,
        )
    }

    /** Finished before any pet existed, so a later re-entry must not bill the first one hatched. */
    @Test
    fun `the finished sessions of a version 1 document come back with their pet growth spent`() {
        val versionOne = sampleDocument().copy(schemaVersion = 1, sessionPetClaim = emptyList(), pet = emptyList())

        val upgraded = SchemaUpgrade.toCurrent(versionOne)

        assertEquals(
            versionOne.workoutSession.filterNot { it.isInProgress }.map { SessionPetClaimRow(it.id) },
            upgraded.sessionPetClaim,
        )
        assertTrue("the fixture stopped holding a finished session", upgraded.sessionPetClaim.isNotEmpty())
        assertTrue(
            "the fixture stopped holding a running session",
            versionOne.workoutSession.any { it.isInProgress },
        )
    }

    /** Version 1 cleared a figure without a trace, so an empty one may be the user's. */
    @Test
    fun `a finished session of a version 1 document with no calories comes back as cleared`() {
        val sample = sampleDocument()
        val finished = sample.workoutSession.first { !it.isInProgress }
        val empty = finished.copy(id = finished.id + 1_000, calories = null, caloriesSource = null)
        val imported = empty.copy(id = finished.id + 2_000, healthConnectId = "3f1c-run")
        val versionOne = sample.copy(schemaVersion = 1, workoutSession = sample.workoutSession + empty + imported)

        val upgraded = SchemaUpgrade.toCurrent(versionOne).workoutSession

        assertEquals("USER", upgraded.single { it.id == empty.id }.caloriesSource)
        // Version 1 never cleared an import's, so one put in by hand is left to take a measurement.
        assertEquals(imported, upgraded.single { it.id == imported.id })
        // A figure keeps the source the file gave it, and a running session has nothing to clear.
        assertEquals(finished, upgraded.single { it.id == finished.id })
        assertEquals(sample.workoutSession.filter { it.isInProgress }, upgraded.filter { it.isInProgress })
    }

    /** No cascade runs for an import from Health Connect, so a version 2 install never claims one. */
    @Test
    fun `a session imported from Health Connect comes back with no pet claim`() {
        val sample = sampleDocument()
        val finished = sample.workoutSession.first { !it.isInProgress }
        val imported = finished.copy(id = finished.id + 1_000, healthConnectId = "3f1c-run")
        val versionOne = sample.copy(
            schemaVersion = 1,
            sessionPetClaim = emptyList(),
            pet = emptyList(),
            workoutSession = sample.workoutSession + imported,
        )

        val upgraded = SchemaUpgrade.toCurrent(versionOne)

        assertTrue(upgraded.sessionPetClaim.none { it.sessionId == imported.id })
        assertTrue(upgraded.sessionPetClaim.any { it.sessionId == finished.id })
    }

    /** The file's catalogue replaces the seed's, so it must carry what `MIGRATION_1_2` would add. */
    @Test
    fun `the seeded cardio rows of a version 1 document come back with their activity`() {
        val treadmill = ExerciseRow(id = 50, name = "Running, Treadmill", equipmentType = "MACHINE")
        val bike = ExerciseRow(id = 51, name = "Bicycling, Stationary", equipmentType = "MACHINE")
        val sprint = ExerciseRow(id = 52, name = "Prowler Sprint", equipmentType = "OTHER")
        val sample = sampleDocument()
        val versionOne = sample.copy(schemaVersion = 1, exercise = sample.exercise + treadmill + bike + sprint)

        val upgraded = SchemaUpgrade.toCurrent(versionOne).exercise.associate { it.id to it.workoutActivity }

        assertEquals("RUNNING", upgraded[treadmill.id])
        assertEquals("BIKING", upgraded[bike.id])
        assertNull(upgraded[sprint.id])
        assertTrue(sample.exercise.all { upgraded.getValue(it.id) == null })
    }

    /** The match is by name, which is safe only on a row the seed wrote and nobody renamed. */
    @Test
    fun `a version 1 row the seed did not write gets no activity, whatever the file claims`() {
        val custom = ExerciseRow(id = 50, name = "Running, Treadmill", equipmentType = "MACHINE", isCustom = true)
        val branded = ExerciseRow(
            id = 51,
            name = "Running, Treadmill",
            equipmentType = "MACHINE",
            machineBrand = "Technogym",
        )
        val unequipped = ExerciseRow(id = 52, name = "Running, Treadmill", equipmentType = null)
        val reEquipped = ExerciseRow(id = 53, name = "Running, Treadmill", equipmentType = "OTHER")
        val claimed = ExerciseRow(id = 54, name = "Bench Press", equipmentType = "BARBELL", workoutActivity = "RUNNING")
        val versionOne = sampleDocument().copy(
            schemaVersion = 1,
            exercise = listOf(custom, branded, unequipped, reEquipped, claimed),
        )

        val upgraded = SchemaUpgrade.toCurrent(versionOne)

        assertTrue(upgraded.exercise.all { it.workoutActivity == null })
    }

    @Test
    fun `a version 1 document cannot smuggle in a table its version never had`() {
        val running = sampleDocument().workoutSession.first { it.isInProgress }.id
        val upgraded = SchemaUpgrade.toCurrent(
            sampleDocument().copy(schemaVersion = 1, sessionPetClaim = listOf(SessionPetClaimRow(running))),
        )

        assertTrue(upgraded.pet.isEmpty())
        assertTrue(upgraded.sessionPetClaim.none { it.sessionId == running })
        assertTrue(upgraded.petState.isEmpty())
        assertTrue(upgraded.petLoadout.isEmpty())
        assertTrue(upgraded.petFeed.isEmpty())
        assertTrue(upgraded.foodSeen.isEmpty())
        assertTrue(upgraded.petUnlock.isEmpty())
        assertTrue(upgraded.deletedHealthConnectSession.isEmpty())
    }

    @Test
    fun `a version 2 document wears its home as a habitat, and keeps every other loadout row`() {
        val versionTwo = sampleDocument().copy(
            schemaVersion = 2,
            petLoadout = listOf(
                PetLoadoutRow(1, "home", "pool"),
                PetLoadoutRow(1, "head", "headband"),
                PetLoadoutRow(2, "tail", "a_newer_gear"),
            ),
        )

        val upgraded = SchemaUpgrade.toCurrent(versionTwo)

        assertEquals(
            listOf(
                PetLoadoutRow(1, "habitat", "pool"),
                PetLoadoutRow(1, "head", "headband"),
                PetLoadoutRow(2, "tail", "a_newer_gear"),
            ),
            upgraded.petLoadout,
        )
        assertEquals(versionTwo.petUnlock, upgraded.petUnlock)
    }

    /** A version 2 feed wrote the row and its meal in the same instant: the row already counts it. */
    @Test
    fun `a version 2 state becomes a checkpoint just after the meal it already counts`() {
        val versionTwo = sampleDocument().copy(
            schemaVersion = 2,
            petState = listOf(PetStateRow(1, fuel = 62, updatedAt = 1_000), PetStateRow(2, 5, Long.MAX_VALUE)),
        )

        val upgraded = SchemaUpgrade.toCurrent(versionTwo)

        assertEquals(listOf(PetStateRow(1, 62, 1_001), PetStateRow(2, 5, Long.MAX_VALUE)), upgraded.petState)
    }

    @Test
    fun `every older version the decoder accepts has a converter`() {
        SchemaUpgrade.READABLE_OLDER_VERSIONS.forEach { version ->
            val upgraded = SchemaUpgrade.toCurrent(sampleDocument().copy(schemaVersion = version))

            assertEquals(ExportDocument.SCHEMA_VERSION, upgraded.schemaVersion)
        }
    }

    @Test
    fun `a version with no converter is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            SchemaUpgrade.toCurrent(sampleDocument().copy(schemaVersion = ExportDocument.SCHEMA_VERSION + 1))
        }
    }
}
