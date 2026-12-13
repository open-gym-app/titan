package com.titan.core.domain.gamification

import com.titan.core.domain.gamification.TitanSimulation.EAT_MILLIS
import com.titan.core.domain.gamification.TitanSimulation.RECENT_MILLIS
import com.titan.core.domain.gamification.TitanSimulation.SLOT_MILLIS
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.model.TitanMeal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TitanSimulationTest {

    @Test
    fun `the activity table is pinned`() {
        assertEquals(
            listOf("rest", "idle", "walk", "swim", "train", "run", "eat"),
            TitanActivity.entries.map { it.key },
        )
        assertEquals(listOf(1, 1, 2, 3, 4, 4, 0), TitanActivity.entries.map { it.fuelPerSlot })
        assertEquals(listOf(3, 3, 3, 2, 2, 2, 0), TitanActivity.entries.map { it.weight })
    }

    @Test
    fun `the same pet, checkpoint, meals and moment give the same life`() {
        val meals = listOf(TitanMeal(at = HOUR * 3, fuel = 40))

        assertEquals(
            TitanSimulation.live(PET, TitanCheckpoint(70, 0), meals, now = HOUR * 30),
            TitanSimulation.live(PET, TitanCheckpoint(70, 0), meals, now = HOUR * 30),
        )
    }

    @Test
    fun `two pets do not live the same day`() {
        val lives = (1L..8L).map { pet -> TitanSimulation.live(pet, TitanCheckpoint(100, 0), emptyList(), HOUR * 10) }

        assertNotEquals(1, lives.map { it.recent }.toSet().size)
    }

    /**
     * The property the design rests on: working the titan out in one go after an absence gives
     * exactly what working it out again and again while the app was open would have given, at
     * every moment, whatever the meals.
     */
    @Test
    fun `catching up after an absence is exactly living through it`() {
        val random = Random(PROPERTY_SEED)
        repeat(PROPERTY_CASES) {
            val case = randomCase(random)
            val direct = TitanSimulation.live(case.seed, case.from, case.meals, case.moments.last())

            var checkpoint = case.from
            case.moments.forEach { moment ->
                val live = TitanSimulation.live(case.seed, checkpoint, case.meals.since(checkpoint), moment)
                assertEquals("read from $checkpoint at $moment, in $case", live, case.lifeAt(moment))
                checkpoint = live.checkpoint
            }
            assertEquals(
                "caught up from the last checkpoint, in $case",
                direct,
                TitanSimulation.live(case.seed, checkpoint, case.meals.since(checkpoint), case.moments.last()),
            )
        }
    }

    @Test
    fun `every life it gives holds together`() {
        val random = Random(PROPERTY_SEED + 1)
        repeat(PROPERTY_CASES) {
            val case = randomCase(random)
            val now = case.moments.last()
            val life = case.lifeAt(now)

            assertTrue(life.fuel in 0..TitanFuel.MAX)
            assertTrue("since ${life.since} is after $now", life.since <= now)
            assertTrue(life.checkpoint.at <= now)
            assertTrue(life.recent.all { it.startedAt < it.endedAt && it.endedAt <= now })
            assertTrue(life.recent.all { it.startedAt >= now - RECENT_MILLIS - SLOT_MILLIS })
            life.recent.zipWithNext { newer, older ->
                assertEquals("bouts are newest first and back to back", older.endedAt, newer.startedAt)
                assertNotEquals("a bout follows a different one", older.activity, newer.activity)
            }
            if (life.activity != TitanActivity.EAT) {
                assertEquals(life.recent.firstOrNull()?.endedAt ?: life.since, life.since)
            }
        }
    }

    @Test
    fun `it picks only what its fuel allows, and burns what it picked`() {
        val random = Random(PROPERTY_SEED + 2)
        repeat(PROPERTY_CASES) {
            val seed = random.nextLong()
            val from = TitanCheckpoint(random.nextInt(0, TitanFuel.MAX + 1), SLOT_MILLIS * random.nextInt(0, 1_000))
            var fuel = from.fuel
            repeat(SLOTS_WALKED) { step ->
                val life = TitanSimulation.live(seed, from, emptyList(), from.at + step * SLOT_MILLIS)

                assertEquals(fuel, life.fuel)
                assertTrue("${life.activity} with $fuel fuel", life.activity.isPickableWith(fuel))
                fuel = (fuel - life.activity.fuelPerSlot).coerceAtLeast(0)
            }
        }
    }

    @Test
    fun `a hungry titan only rests, idles or walks`() {
        assertEquals(
            listOf(TitanActivity.REST, TitanActivity.IDLE, TitanActivity.WALK),
            TitanActivity.entries.filter { it.isPickableWith(TitanFuel.LOW_BELOW - 1) },
        )
        assertEquals(
            listOf(
                TitanActivity.REST,
                TitanActivity.IDLE,
                TitanActivity.WALK,
                TitanActivity.SWIM,
                TitanActivity.TRAIN,
                TitanActivity.RUN,
            ),
            TitanActivity.entries.filter { it.isPickableWith(TitanFuel.LOW_BELOW) },
        )
    }

    @Test
    fun `an empty titan rests until it is fed, burning nothing`() {
        val life = TitanSimulation.live(PET, TitanCheckpoint(0, 0), emptyList(), now = HOUR * 20)

        assertEquals(0, life.fuel)
        assertEquals(TitanActivity.REST, life.activity)
        assertEquals("one rest, as far back as it looks", HOUR * 20 - RECENT_MILLIS, life.since)
        assertTrue(life.recent.isEmpty())
        assertEquals(listOf(TitanActivity.REST), TitanActivity.entries.filter { it.isPickableWith(0) })
    }

    @Test
    fun `a titan left for ten years has run dry and is resting, and says so at once`() {
        val tenYears = 10 * 365 * DAY

        val life = TitanSimulation.live(PET, TitanCheckpoint(TitanFuel.MAX, 0), emptyList(), tenYears)

        assertEquals(0, life.fuel)
        assertEquals(TitanActivity.REST, life.activity)
        assertEquals(TitanCheckpoint(0, tenYears - RECENT_MILLIS), life.checkpoint)
    }

    @Test
    fun `a meal adds its fuel at once, up to a full tank`() {
        val from = TitanCheckpoint(60, 0)
        val before = TitanSimulation.live(PET, from, emptyList(), now = MINUTE * 10)
        val fed = TitanSimulation.live(PET, from, listOf(TitanMeal(MINUTE * 10, 25)), now = MINUTE * 10)
        val stuffed = TitanSimulation.live(PET, from, listOf(TitanMeal(MINUTE * 10, 90)), now = MINUTE * 10)

        assertEquals(60, before.fuel)
        assertEquals(85, fed.fuel)
        assertEquals(TitanFuel.MAX, stuffed.fuel)
    }

    @Test
    fun `a fed titan eats for a moment, then goes back to what the slot holds`() {
        val from = TitanCheckpoint(60, 0)
        val meals = listOf(TitanMeal(MINUTE * 10, 25))
        val unfed = TitanSimulation.live(PET, from, emptyList(), now = MINUTE * 13)

        val eating = TitanSimulation.live(PET, from, meals, now = MINUTE * 10 + EAT_MILLIS - 1)
        val after = TitanSimulation.live(PET, from, meals, now = MINUTE * 10 + EAT_MILLIS)

        assertEquals(TitanActivity.EAT, eating.activity)
        assertEquals(MINUTE * 10, eating.since)
        assertEquals("what it was doing until the meal", listOf(unfed.activity), eating.recent.map { it.activity })
        assertEquals("a feed never re-rolls the slot", unfed.activity, after.activity)
        assertEquals(unfed.since, after.since)
    }

    @Test
    fun `an empty titan fed wakes in the next slot with what the meal gave`() {
        val meals = listOf(TitanMeal(HOUR * 5 + MINUTE, 40))

        val sameSlot = TitanSimulation.live(PET, TitanCheckpoint(0, 0), meals, now = HOUR * 5 + MINUTE * 20)
        val nextSlot = TitanSimulation.live(PET, TitanCheckpoint(0, 0), meals, now = HOUR * 5 + SLOT_MILLIS)

        assertEquals(TitanActivity.REST, sameSlot.activity)
        assertEquals(40, sameSlot.fuel)
        assertEquals("the rest it woke from costs its slot", 39, nextSlot.fuel)
    }

    @Test
    fun `meals before the checkpoint or after now are not counted`() {
        val from = TitanCheckpoint(50, HOUR)
        val meals = listOf(TitanMeal(HOUR - 1, 30), TitanMeal(HOUR + MINUTE * 31, 30))

        assertEquals(50, TitanSimulation.live(PET, from, meals, now = HOUR + MINUTE * 5).fuel)
    }

    @Test
    fun `a clock set back before the checkpoint changes nothing and throws nothing`() {
        val life = TitanSimulation.live(PET, TitanCheckpoint(70, HOUR * 10), emptyList(), now = HOUR)

        assertEquals(70, life.fuel)
        assertEquals(HOUR, life.since)
        assertEquals(TitanCheckpoint(70, HOUR), life.checkpoint)
    }

    @Test
    fun `fuel out of range is pulled into it`() {
        assertEquals(TitanFuel.MAX, TitanSimulation.live(PET, TitanCheckpoint(500, 0), emptyList(), now = 1).fuel)
        assertEquals(0, TitanSimulation.live(PET, TitanCheckpoint(-5, 0), emptyList(), now = 1).fuel)
    }

    @Test
    fun `a young titan's checkpoint is where it started`() {
        val from = TitanCheckpoint(80, HOUR * 3 + 7)

        assertEquals(from, TitanSimulation.live(PET, from, emptyList(), now = HOUR * 6).checkpoint)
    }

    @Test
    fun `the picks follow the weights`() {
        val counts = (0L until DRAWS).map { pet ->
            TitanSimulation.live(pet, TitanCheckpoint(TitanFuel.MAX, 0), emptyList(), now = 1).activity
        }.groupingBy { it }.eachCount()
        val total = TitanActivity.entries.sumOf { it.weight }

        TitanActivity.entries.forEach { activity ->
            val expected = DRAWS * activity.weight / total
            val seen = counts[activity] ?: 0
            val slack = DRAWS / 50
            assertTrue(
                "$activity drawn $seen times, expected about $expected",
                seen in expected - slack..expected + slack,
            )
        }
    }

    private fun randomCase(random: Random): Case {
        val start = random.nextLong(0, DAY * 400)
        val span = random.nextLong(1, DAY * 6)
        val meals = List(random.nextInt(0, 12)) {
            TitanMeal(at = start + random.nextLong(-HOUR, span + HOUR), fuel = random.nextInt(1, 60))
        }
        val moments = List(random.nextInt(1, 40)) { start + random.nextLong(0, span) }.sorted()
        return Case(
            seed = random.nextLong(),
            from = TitanCheckpoint(fuel = random.nextInt(0, TitanFuel.MAX + 1), at = start),
            meals = meals,
            moments = moments,
        )
    }

    private data class Case(
        val seed: Long,
        val from: TitanCheckpoint,
        val meals: List<TitanMeal>,
        val moments: List<Long>,
    ) {
        fun lifeAt(moment: Long): TitanLife = TitanSimulation.live(seed, from, meals, moment)
    }

    private fun List<TitanMeal>.since(checkpoint: TitanCheckpoint) = filter { it.at >= checkpoint.at }

    private companion object {
        const val PET = 42L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
        const val PROPERTY_SEED = 286L
        const val PROPERTY_CASES = 400
        const val SLOTS_WALKED = 60
        const val DRAWS = 15_000
    }
}
