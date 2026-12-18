package com.titan.core.data.repository

import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.domain.gamification.TitanPause
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanMeal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    // ─── Several titans, one alive ──────────────────────────────────────────────────────

    @Test
    fun `only one titan is active at a time, however often the user switches`() =
        runBlocking {
            val first = hatch()
            val second = hatch()
            val third = hatch()

            for (id in listOf(second, third, first, third)) {
                now += HOUR
                assertTrue(repository.activate(id))
                assertEquals(1, countRows("pet WHERE is_active = 1"))
                assertEquals(id, pets.observeActive().first()?.id)
            }
            assertEquals(3, pets.count())
        }

    @Test
    fun `a titan not kept is not made active, and the active one stays`() =
        runBlocking {
            val first = hatch()
            val second = hatch()
            pets.release(second, Instant.ofEpochMilli(now))

            assertFalse(repository.activate(second))
            assertFalse(repository.activate(404))
            assertTrue(repository.activate(first))

            assertEquals(first, pets.observeActive().first()?.id)
            assertEquals(1, countRows("pet WHERE is_active = 1"))
        }

    @Test
    fun `an inactive titan is paused, and its clock does not move while it waits`() =
        runBlocking {
            hatch()
            val waiting = hatch()
            now = HATCHED_AT + 3 * DAY

            val read = repository.observe(waiting).first()!!

            assertEquals(TitanPause.paused(TitanCheckpoint(TitanFuel.START, HATCHED_AT)), read)
            assertEquals(TitanFuel.START, read.fuel)
            // A paused titan takes no update, so nothing fed to it is spent.
            assertNull(repository.update(waiting) { _, _ -> error("not called") })
            assertEquals(HATCHED_AT, db.petStateDao().get(waiting)!!.updatedAt)
        }

    @Test
    fun `a switch pauses the titan let go at its fuel, and resumes the other with no backlog`() =
        runBlocking {
            val first = hatch()
            val second = hatch()
            now = HATCHED_AT + 5 * HOUR
            val firstAtSwitch = repository.observe(first).first()!!.fuel

            repository.activate(second)

            // The one let go stops where it stood, and stays there a week later.
            val pausedAt = now
            assertEquals(TitanCheckpoint(firstAtSwitch, pausedAt), checkpointOf(first))
            now += 7 * DAY
            assertEquals(TitanPause.paused(TitanCheckpoint(firstAtSwitch, pausedAt)), repository.observe(first).first())

            // Made active again, it starts from that fuel at that moment: none of the week is run.
            repository.activate(first)
            assertEquals(TitanCheckpoint(firstAtSwitch, now), checkpointOf(first))
            val resumedAt = now
            now += HOUR
            assertEquals(
                TitanSimulation.live(first, TitanCheckpoint(firstAtSwitch, resumedAt), emptyList(), now),
                repository.observe(first).first(),
            )
        }

    @Test
    fun `releasing the active titan resumes the one that takes over, with no backlog`() =
        runBlocking {
            val first = hatch()
            val second = hatch()
            now = HATCHED_AT + 4 * DAY

            pets.release(first, Instant.ofEpochMilli(now))

            assertEquals(second, pets.observeActive().first()?.id)
            assertEquals(TitanCheckpoint(TitanFuel.START, now), checkpointOf(second))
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

    private suspend fun checkpointOf(petId: Long): TitanCheckpoint =
        db.petStateDao().get(petId)!!.let { TitanCheckpoint(it.fuel, it.updatedAt) }

    private fun item(id: String) = CollectedItemEntity(collectibleId = id, source = "session_finished", acquiredAt = 0)

    private companion object {
        const val HOUR = 60 * 60 * 1000L
        const val DAY = 24 * HOUR
        const val HATCHED_AT = 1_788_603_600_000L
    }
}
