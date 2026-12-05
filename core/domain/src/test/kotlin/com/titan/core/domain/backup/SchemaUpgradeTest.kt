package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.SessionPetClaimRow
import org.junit.Assert.assertEquals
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
