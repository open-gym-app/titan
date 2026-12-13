package com.titan.core.data.repository

import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanMeal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class TitanLifeRepositoryImplTest : RoomTestBase() {

    private var now = HATCHED_AT
    private val pets by lazy { PetRepositoryImpl(db.petDao()) }
    private val repository by lazy { TitanLifeRepositoryImpl(db) { now } }

    @Test
    fun `a hatch writes the checkpoint its life starts from`() =
        runBlocking {
            val petId = hatch()

            val row = db.petStateDao().get(petId)!!

            assertEquals(TitanFuel.START, row.fuel)
            assertEquals(HATCHED_AT, row.updatedAt)
        }

    @Test
    fun `a read simulates from the checkpoint to now and never writes`() =
        runBlocking {
            val petId = hatch()
            now = HATCHED_AT + DAY

            val read = repository.observe(petId).first()!!

            assertEquals(
                TitanSimulation.live(petId, TitanCheckpoint(TitanFuel.START, HATCHED_AT), emptyList(), now),
                read,
            )
            assertEquals(HATCHED_AT, db.petStateDao().get(petId)!!.updatedAt)
        }

    @Test
    fun `a meal is read back as the fuel of its food, at the moment it was eaten`() =
        runBlocking {
            val petId = hatch()
            now = HATCHED_AT + HOUR
            eat(petId, "rice", at = now)

            val read = repository.observe(petId).first()!!

            val expected = TitanSimulation.live(
                petId,
                TitanCheckpoint(TitanFuel.START, HATCHED_AT),
                listOf(TitanMeal(now, fuel = 30)),
                now,
            )
            assertEquals(expected, read)
            assertEquals(TitanActivity.EAT, read.activity)
        }

    @Test
    fun `a meal this build cannot name counts for nothing`() =
        runBlocking {
            val petId = hatch()
            now = HATCHED_AT + HOUR
            eat(petId, "ambrosia", at = now)

            assertEquals(
                TitanSimulation.live(petId, TitanCheckpoint(TitanFuel.START, HATCHED_AT), emptyList(), now),
                repository.observe(petId).first(),
            )
        }

    @Test
    fun `an update moves the checkpoint forward and changes nothing a read sees`() =
        runBlocking {
            val petId = hatch()
            eat(petId, "steak", at = HATCHED_AT + HOUR)
            now = HATCHED_AT + 3 * DAY
            val before = repository.observe(petId).first()!!

            val seen = repository.update(petId) { life, at -> life to at }

            assertEquals(before to now, seen)
            assertEquals(
                before.checkpoint,
                db.petStateDao().get(petId)!!.let { TitanCheckpoint(it.fuel, it.updatedAt) },
            )
            assertEquals(before, repository.observe(petId).first())
            now += 7 * HOUR
            assertEquals(
                TitanSimulation.live(
                    petId,
                    TitanCheckpoint(TitanFuel.START, HATCHED_AT),
                    listOf(TitanMeal(HATCHED_AT + HOUR, 40)),
                    now,
                ),
                repository.observe(petId).first(),
            )
        }

    @Test
    fun `a pet with no checkpoint starts from its hatch`() =
        runBlocking {
            val petId = hatch()
            db.openHelper.writableDatabase.execSQL("DELETE FROM pet_state")
            now = HATCHED_AT + HOUR

            assertEquals(
                TitanSimulation.live(petId, TitanCheckpoint(TitanFuel.START, HATCHED_AT), emptyList(), now),
                repository.observe(petId).first(),
            )
        }

    @Test
    fun `a pet that is not there has no life and no update`() =
        runBlocking {
            assertNull(repository.observe(404).first())
            assertNull(repository.update(404) { _, _ -> error("not called") })
        }

    @Test
    fun `deleting a pet deletes its checkpoint`() =
        runBlocking {
            val petId = hatch()

            db.openHelper.writableDatabase.execSQL("DELETE FROM pet WHERE id = $petId")

            assertEquals(0, countRows("pet_state"))
        }

    private suspend fun hatch(): Long {
        val egg = db.collectedItemDao().insert(item("pet_egg"))
        return pets.hatch(egg, "iron_cub", Instant.ofEpochMilli(HATCHED_AT)).pet.id
    }

    private suspend fun eat(
        petId: Long,
        food: String,
        at: Long,
    ) {
        val item = db.collectedItemDao().insert(item(food))
        db.pantryDao().insertFeed(PetFeedEntity(collectedItemId = item, petId = petId, fedAt = at))
    }

    private fun item(id: String) = CollectedItemEntity(collectibleId = id, source = "session_finished", acquiredAt = 0)

    private companion object {
        const val HOUR = 60 * 60 * 1000L
        const val DAY = 24 * HOUR
        const val HATCHED_AT = 1_788_603_600_000L
    }
}
