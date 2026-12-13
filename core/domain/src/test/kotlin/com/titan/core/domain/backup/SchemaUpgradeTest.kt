package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.PetBackdropRow
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetStateRow
import com.titan.core.domain.backup.model.PetUnlockRow
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.backup.model.UnlockDropRow
import com.titan.core.domain.gamification.Drops
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.PetStage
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
            petBackdrop = emptyList(),
            petUnlock = emptyList(),
            unlockDrop = emptyList(),
            deletedHealthConnectSession = emptyList(),
        )

        val upgraded = SchemaUpgrade.toCurrent(versionOne)

        assertEquals(
            versionOne.copy(
                schemaVersion = ExportDocument.SCHEMA_VERSION,
                sessionPetClaim = upgraded.sessionPetClaim,
                petUnlock = upgraded.petUnlock,
                unlockDrop = claimedMilestonesOf(versionOne),
            ),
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
        assertEquals(versionTwoUnlocksOf(sampleDocument()), upgraded.petUnlock)
        assertTrue(upgraded.deletedHealthConnectSession.isEmpty())
    }

    @Test
    fun `a version 2 home becomes the backdrop, and its other loadout rows move onto the body`() {
        val versionTwo = sampleDocument().copy(
            schemaVersion = 2,
            petLoadout = listOf(
                PetLoadoutRow(1, "home", "pool"),
                PetLoadoutRow(1, "head", "headband"),
                PetLoadoutRow(1, "face", "shades"),
                PetLoadoutRow(1, "chest", "medal"),
                PetLoadoutRow(2, "chest", "medal"),
                PetLoadoutRow(2, "neck", "scarf"),
                PetLoadoutRow(2, "tail", "a_newer_gear"),
            ),
            petBackdrop = emptyList(),
        )

        val upgraded = SchemaUpgrade.toCurrent(versionTwo)

        assertEquals(
            listOf(
                PetLoadoutRow(1, "head", "headband"),
                PetLoadoutRow(2, "neck", "scarf"),
                PetLoadoutRow(2, "tail", "a_newer_gear"),
                PetLoadoutRow(1, "eyes", "shades"),
                PetLoadoutRow(1, "neck", "medal"),
            ),
            upgraded.petLoadout,
        )
        assertEquals(listOf(PetBackdropRow(1, "pool")), upgraded.petBackdrop)
        assertEquals(versionTwo.petUnlock.map { it.key }, upgraded.petUnlock.map { it.key })
    }

    @Test
    fun `a version 2 unlock was earned before drops and on show, so no origin and seen as of its unlock`() {
        val versionTwo = sampleDocument().copy(
            schemaVersion = 2,
            petUnlock = listOf(
                PetUnlockRow("sauna", 2500, origin = "level:9", seenAt = null),
                PetUnlockRow("chalk", 2600),
            ),
        )

        assertEquals(
            listOf(
                PetUnlockRow("sauna", 2500, origin = null, seenAt = 2500),
                PetUnlockRow("chalk", 2600, origin = null, seenAt = 2600),
            ),
            SchemaUpgrade.toCurrent(versionTwo).petUnlock,
        )
    }

    /** As `MIGRATION_1_2` leaves an upgraded install: the claims below mean nothing else would give them. */
    @Test
    fun `a version 1 document owns what version 2's milestones give its training`() {
        fun unlocksAt(level: Int) =
            SchemaUpgrade.toCurrent(
                sampleDocument().let { document ->
                    document.copy(
                        schemaVersion = 1,
                        userProgress = document.userProgress.map { it.copy(currentLevel = level) },
                    )
                },
            ).petUnlock

        // The sample's best streak is eleven weeks, and it covers far less than 100 km.
        assertEquals(
            versionTwoUnlocksOf(sampleDocument()),
            unlocksAt(level = 8),
        )
        assertEquals(listOf("sauna", "chalk", "cape"), unlocksAt(level = 40).map { it.key })
    }

    @Test
    fun `a version 1 document's distance counts the completed sets of its finished sessions`() {
        fun unlocksWith(completed: Boolean) =
            SchemaUpgrade.toCurrent(
                sampleDocument().let { document ->
                    document.copy(
                        schemaVersion = 1,
                        userProgress = emptyList(),
                        workoutSession = document.workoutSession.map { it.copy(isInProgress = false) },
                        workoutSet = document.workoutSet.take(1).map {
                            it.copy(distance = 10_000_000, isCompleted = completed)
                        },
                    )
                },
            ).petUnlock.map { it.key }

        assertEquals(listOf("trail", "cap"), unlocksWith(completed = true))
        assertEquals(emptyList<String>(), unlocksWith(completed = false))
    }

    /** A level no training reaches would otherwise claim an event per level, up to two billion of them. */
    @Test
    fun `a level off the curve claims the levels its total buys, and no level claims past the last drop`() {
        fun claimsAt(level: Int) =
            SchemaUpgrade.toCurrent(
                sampleDocument().let { document ->
                    document.copy(
                        schemaVersion = 2,
                        achievement = emptyList(),
                        userProgress = document.userProgress.map { it.copy(currentLevel = level) },
                    )
                },
            ).unlockDrop.size

        val bought = XpCalculator.levelForTotalXp(sampleDocument().userProgress.single().totalXp)
        assertEquals(bought - 1, claimsAt(Int.MAX_VALUE))
        assertEquals(bought - 1, claimsAt(0))
        assertEquals(Drops.LAST_DROP_LEVEL - 1, claimsAt(XpCalculator.MAX_LEVEL))
    }

    /** Version 2 paid those milestones with its own unlocks: the restore must not roll them again. */
    @Test
    fun `a version 2 document claims every level-up and achievement it reached, dropping nothing`() {
        val versionTwo = sampleDocument().copy(schemaVersion = 2)

        val upgraded = SchemaUpgrade.toCurrent(versionTwo)

        assertEquals(
            (2..8).map { "level:$it" } + listOf("achievement:first_workout", "achievement:from_a_newer_version"),
            upgraded.unlockDrop.map { it.event },
        )
        assertTrue(upgraded.unlockDrop.all { it.itemKey == null && it.seen && it.rolledAt == versionTwo.exportedAt })
    }

    @Test
    fun `a version 2 document with no progress row and no achievement claims nothing`() {
        val versionTwo = sampleDocument().copy(schemaVersion = 2, userProgress = emptyList(), achievement = emptyList())

        assertEquals(emptyList<UnlockDropRow>(), SchemaUpgrade.toCurrent(versionTwo).unlockDrop)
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

    /** Branches are decided from the restored history after it; the converter only marks what was seen. */
    @Test
    fun `a version 3 pet comes back with no branch, its juvenile form seen once it is one`() {
        val versionThree = sampleDocument().copy(schemaVersion = 3)
        val grown = versionThree.pet.first().copy(xp = XpCalculator.xpRequiredForLevel(PetStage.JUVENILE.fromLevel))
        val fresh = versionThree.pet.first().copy(id = 9, xp = 0, branch = "power", steadfast = true)

        val upgraded = SchemaUpgrade.toCurrent(versionThree.copy(pet = listOf(grown, fresh)))

        assertEquals(
            listOf(
                grown.copy(formSeen = "iron_cub.juvenile"),
                fresh.copy(branch = null, steadfast = false, formSeen = null),
            ),
            upgraded.pet,
        )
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
