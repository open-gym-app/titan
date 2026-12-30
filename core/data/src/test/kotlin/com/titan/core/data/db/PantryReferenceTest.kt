package com.titan.core.data.db

import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.data.repository.PantryRepositoryImpl
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.PantrySource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/** The pantry against the same pantry folded in memory from every drop in stock, over random drops and feeds. */
class PantryReferenceTest : RoomTestBase() {

    private val random = Random(11)
    private val pantry by lazy { PantryRepositoryImpl(db) }

    @Test
    fun `the pantry is the one every drop in stock adds up to`() =
        runBlocking {
            val sessionIds = MutableList(6) { index ->
                db.workoutSessionDao().insert(
                    session(isInProgress = false, createdAt = index.toLong(), completedAt = 10L + index),
                )
            }
            val foods = Collectibles.FOOD.map { it.id }
            assertEquals(pantryOfEveryDrop(foods), pantry.observePantry().first())

            repeat(400) {
                val food = foods.random(random)
                when (random.nextInt(10)) {
                    in 0..4 -> db.collectedItemDao().insert(
                        CollectedItemEntity(
                            collectibleId = if (random.nextInt(8) == 0) Collectibles.PET_EGG.id else food,
                            source = "SESSION_FINISHED",
                            acquiredAt = random.nextLong(5),
                            sessionId = sessionIds.randomOrNull(random).takeIf { random.nextInt(4) > 0 },
                        ),
                    )

                    in 5..7 -> pantry.oldestInStock(food)?.let { id ->
                        db.pantryDao().insertFeed(PetFeedEntity(collectedItemId = id, petId = null, fedAt = 0))
                    }

                    8 -> pantry.markSeen(food)

                    else -> if (random.nextInt(10) == 0) {
                        sessionIds.randomOrNull(random)?.let {
                            db.workoutSessionDao().delete(it)
                            sessionIds -= it
                        }
                    }
                }
                assertEquals(pantryOfEveryDrop(foods), pantry.observePantry().first())
            }
        }

    private fun pantryOfEveryDrop(ids: List<String>): List<PantryEntry> {
        val byFood = db.rowsOf(
            """
        SELECT ci.id, ci.collectible_id, ci.acquired_at, ci.session_id,
            ws.name AS session_name, ws.completed_at AS session_finished_at,
            COALESCE(fs.seen_up_to, 0) AS seen_up_to
        FROM collected_item ci
        LEFT JOIN pet_feed pf ON pf.collected_item_id = ci.id
        LEFT JOIN workout_session ws ON ws.id = ci.session_id
        LEFT JOIN food_seen fs ON fs.collectible_id = ci.collectible_id
        WHERE pf.collected_item_id IS NULL AND ci.collectible_id IN (${ids.joinToString { "'$it'" }})
        ORDER BY ci.acquired_at, ci.id
            """,
        ).groupBy { it[1] }
        return Collectibles.FOOD.map { food ->
            val held = byFood[food.id].orEmpty()
            val newest = held.lastOrNull()
            PantryEntry(
                food = food,
                count = held.size,
                isNew = held.any { checkNotNull(it[0]).toLong() > checkNotNull(it[6]).toLong() },
                newestFrom = newest?.get(3)?.let { PantrySource(it.toLong(), newest[4], newest[5]?.toLong()) },
            )
        }
    }
}
