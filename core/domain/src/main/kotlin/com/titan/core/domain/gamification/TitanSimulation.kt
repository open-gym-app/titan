package com.titan.core.domain.gamification

import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanBout
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.model.TitanMeal
import kotlin.random.Random

/**
 * The titan's life, as one pure function of time: [live].
 *
 * ### A day in slots
 *
 * Time is cut into half-hour slots on the clock ([SLOT_MILLIS] since the epoch). At the start of
 * each slot the titan picks what to do with it, at random among the activities its fuel allows,
 * weighted by [TitanActivity.weight]; at its end it has burned that activity's
 * [TitanActivity.fuelPerSlot]. A meal adds its fuel the moment it is eaten, up to a full tank,
 * and the titan is drawn eating for [EAT_MILLIS] after it; what it does with the rest of the slot
 * was decided at the slot's start, so a feed never re-rolls it.
 *
 * ### The draw is seeded, so nothing is stored but the inputs
 *
 * Each slot's draw comes from a generator seeded by the pet ([live]'s `seed`) and the slot's
 * number, so the same pet in the same slot with the same fuel always picks the same thing. There
 * is no background job and no alarm: the titan's whole life between two moments follows from a
 * [TitanCheckpoint] and the meals eaten since, and is worked out when something looks.
 * Working it out in one go after a week away and working it out every thirty seconds while the
 * screen is open give the same answer — [TitanLife.checkpoint] is the proof's other half: starting
 * again from it changes nothing.
 *
 * ### An empty tank
 *
 * Under [TitanFuel.LOW_BELOW] the titan only does what costs little: it rests, idles or walks. At
 * zero it only rests, and resting on empty burns nothing — no death, no guilt — so it rests until
 * it is fed. That is also what bounds the work: every slot with fuel in the tank burns at least
 * one, so a meal is spent within [TitanFuel.MAX] slots, and an empty stretch is skipped whole, so
 * a read costs at most that many steps a meal however long the titan was left alone.
 */
object TitanSimulation {

    /** How long one slot lasts: half an hour, on the clock. */
    const val SLOT_MILLIS: Long = 30 * 60 * 1000L

    /** How far back [TitanLife.recent] looks: half a day. */
    const val RECENT_MILLIS: Long = 12 * 60 * 60 * 1000L

    /** How long the titan is drawn eating after a meal. */
    const val EAT_MILLIS: Long = 2 * 60 * 1000L

    /**
     * The titan as of [now].
     *
     * @param seed what the titan's picks are drawn from; the pet id.
     * @param from where to start. A fuel out of range is pulled into it, and a moment after
     *   [now] — a clock set back — is taken as [now]: time does not run backwards here.
     * @param meals the feeds since [from], in any order. Ones before [from] are already counted
     *   in it and ones after [now] have not happened yet; both are passed over.
     */
    fun live(
        seed: Long,
        from: TitanCheckpoint,
        meals: List<TitanMeal>,
        now: Long,
    ): TitanLife {
        val origin = TitanCheckpoint(fuel = from.fuel.coerceIn(0, TitanFuel.MAX), at = minOf(from.at, now))
        val eaten = meals.filter { it.at in origin.at..now }.sortedBy { it.at }
        val checkpointAt = slotStart(slotOf(now - RECENT_MILLIS))
        val timeline = Timeline(windowStart = maxOf(origin.at, checkpointAt))
        var checkpoint = origin
        var fuel = origin.fuel
        var slot = slotOf(origin.at)
        var start = origin.at
        var nextMeal = 0
        while (true) {
            if (start == checkpointAt) checkpoint = TitanCheckpoint(fuel, start)
            val wakes = eaten.getOrNull(nextMeal)?.let { slotOf(it.at) } ?: slotOf(now)
            if (fuel == 0 && wakes > slot) {
                // Empty, with nothing to eat before a later slot: it rests on empty until then,
                // burning nothing, so the whole stretch is one step.
                val until = slotStart(wakes)
                timeline.add(TitanActivity.REST, start, until)
                if (checkpointAt > start && checkpointAt < until) checkpoint = TitanCheckpoint(0, checkpointAt)
                slot = wakes
                start = until
                continue
            }

            val activity = pick(seed, slot, fuel)
            val end = slotStart(slot + 1)
            val ateUntil = minOf(end, now + 1)
            while (nextMeal < eaten.size && eaten[nextMeal].at < ateUntil) {
                fuel = minOf(fuel + eaten[nextMeal++].fuel, TitanFuel.MAX)
            }
            if (now < end) {
                timeline.add(activity, start, now, current = true)
                return timeline.life(fuel, checkpoint, lastMeal = eaten.lastOrNull(), now)
            }
            timeline.add(activity, start, end)
            fuel = (fuel - activity.fuelPerSlot).coerceAtLeast(0)
            slot += 1
            start = end
        }
    }

    /** What the titan does in [slot] with [fuel] at its start. */
    private fun pick(
        seed: Long,
        slot: Long,
        fuel: Int,
    ): TitanActivity {
        val eligible = TitanActivity.entries.filter { it.isPickableWith(fuel) }
        var roll = Random(seed xor (slot * SEED_MIX)).nextInt(eligible.sumOf { it.weight })
        return eligible.first { activity ->
            roll -= activity.weight
            roll < 0
        }
    }

    private fun slotOf(at: Long): Long = Math.floorDiv(at, SLOT_MILLIS)

    private fun slotStart(slot: Long): Long = slot * SLOT_MILLIS

    /** An odd constant, so that consecutive slots seed far-apart generators. */
    private const val SEED_MIX = -0x61c8864680b583ebL

    /** The bouts a run lays down, cut to what [TitanLife.recent] looks back on. */
    private class Timeline(private val windowStart: Long) {

        private val bouts = ArrayList<TitanBout>()

        /**
         * Records [activity] from [start] to [end], as much of it as falls in the window, joined
         * to the bout before it when that was the same activity. The [current] one is recorded
         * even when it has only just begun, so [life] always has a bout to read the present from.
         */
        fun add(
            activity: TitanActivity,
            start: Long,
            end: Long,
            current: Boolean = false,
        ) {
            val from = maxOf(start, windowStart)
            if (from >= end && !current) return
            val last = bouts.lastOrNull()
            if (last != null && last.activity == activity && last.endedAt == from) {
                bouts[bouts.lastIndex] = last.copy(endedAt = end)
            } else {
                bouts += TitanBout(activity, from, end)
            }
        }

        /** The life the bouts so far describe, the last of them being the present. */
        fun life(
            fuel: Int,
            checkpoint: TitanCheckpoint,
            lastMeal: TitanMeal?,
            now: Long,
        ): TitanLife {
            val current = bouts.last()
            val eating = lastMeal?.takeIf { now - it.at < EAT_MILLIS }
            return if (eating != null) {
                TitanLife(
                    fuel = fuel,
                    activity = TitanActivity.EAT,
                    since = eating.at,
                    recent = bouts.filter { it.endedAt > it.startedAt }.asReversed(),
                    checkpoint = checkpoint,
                )
            } else {
                TitanLife(
                    fuel = fuel,
                    activity = current.activity,
                    since = current.startedAt,
                    recent = bouts.subList(0, bouts.lastIndex).asReversed().toList(),
                    checkpoint = checkpoint,
                )
            }
        }
    }
}
