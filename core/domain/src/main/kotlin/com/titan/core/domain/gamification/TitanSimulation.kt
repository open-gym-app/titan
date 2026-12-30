package com.titan.core.domain.gamification

import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanBout
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.model.TitanMeal
import kotlin.random.Random

/**
 * The titan's life, as one pure function of time: [live]. Time is cut into half-hour slots on the clock ([SLOT_MILLIS]
 * since the epoch).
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
     * Proof: `gamification/life-does-not-depend-on-the-checkpoint`.
     *
     * @param seed what the titan's picks are drawn from; the pet id.
     * @param from where to start.
     * @param meals the feeds since [from], in any order.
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

    /** An odd constant. */
    private const val SEED_MIX = -0x61c8864680b583ebL

    /** The bouts a run lays down, cut to what [TitanLife.recent] looks back on. */
    private class Timeline(private val windowStart: Long) {

        private val bouts = ArrayList<TitanBout>()

        /**
         * Records [activity] from [start] to [end], as much of it as falls in the window, joined to the bout before it
         * when that was the same activity.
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
