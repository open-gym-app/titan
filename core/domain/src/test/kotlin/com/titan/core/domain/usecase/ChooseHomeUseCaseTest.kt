package com.titan.core.domain.usecase

import com.titan.core.domain.model.HomeResult
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanPlace
import com.titan.core.domain.model.UnlockCondition
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class ChooseHomeUseCaseTest {

    private val pets = FakePetRepository()
    private val unlocks = FakeUnlockRepository()
    private val loadout = FakeLoadoutRepository()
    private val home = ChooseHomeUseCase(pets, unlocks, loadout)

    @Test
    fun `an owned place becomes home, replacing the last one`() =
        runTest {
            val pet = hatch()

            assertEquals(HomeResult.Chosen(TitanPlace.POOL), home(pet, "pool"))
            assertEquals(HomeResult.Chosen(TitanPlace.TRACK), home(pet, "track"))

            assertEquals(mapOf("home" to "track"), loadout.of(pet))
        }

    @Test
    fun `a locked place is refused with what it needs, and an earned one is not`() =
        runTest {
            val pet = hatch()

            assertEquals(HomeResult.Locked(UnlockCondition.StreakWeeks(weeks = 8)), home(pet, "sauna"))
            assertEquals(emptyMap<String, String>(), loadout.of(pet))

            unlocks.unlock(setOf("sauna"), at = 1)
            assertEquals(HomeResult.Chosen(TitanPlace.SAUNA), home(pet, "sauna"))
        }

    @Test
    fun `an unknown place or pet is answered, not thrown`() =
        runTest {
            val pet = hatch()

            assertEquals(HomeResult.NotPlace, home(pet, "moon"))
            assertEquals(HomeResult.NotFound, home(pet + 1, "pool"))
        }

    @Test
    fun `leaving home clears it and keeps the gear on`() =
        runTest {
            val pet = hatch()
            WearGearUseCase(pets, unlocks, loadout).wear(pet, "headband")
            home(pet, "ring")

            home.leave(pet)

            assertEquals(mapOf("head" to "headband"), loadout.of(pet))
        }

    @Test
    fun `the titan is drawn where its activity happens, else at home`() {
        val loadout = mapOf("home" to "dojo", "head" to "crown")

        assertEquals(TitanPlace.TRACK, TitanPlace.drawnAt(TitanActivity.RUN, loadout))
        assertEquals(TitanPlace.DOJO, TitanPlace.drawnAt(TitanActivity.REST, loadout))
        assertNull(TitanPlace.drawnAt(TitanActivity.IDLE, emptyMap()))
        // A newer build's place reads as no home rather than a crash.
        assertNull(TitanPlace.drawnAt(TitanActivity.EAT, mapOf("home" to "volcano")))
    }

    private suspend fun hatch(): Long =
        pets.hatch(collectedItemId = 1, speciesId = "iron_cub", hatchedAt = Instant.EPOCH).pet.id
}
