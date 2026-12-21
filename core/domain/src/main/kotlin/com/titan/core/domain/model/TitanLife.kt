package com.titan.core.domain.model

/**
 * Something the titan does with its time. **The titan picks for itself**: nobody chooses an
 * activity for it. Each half hour it draws one at random from the ones its fuel allows, weighted
 * by [weight] — see [com.titan.core.domain.gamification.TitanSimulation].
 *
 * | Activity | Fuel a slot | Weight | Needs fuel |
 * | --- | --- | --- | --- |
 * | `REST` | 1 | 3 | — (the only one left at 0) |
 * | `IDLE` | 1 | 3 | 1 |
 * | `WALK` | 2 | 3 | 1 |
 * | `SWIM` | 3 | 2 | 25 |
 * | `TRAIN` | 4 | 2 | 25 |
 * | `RUN` | 4 | 2 | 25 |
 * | `EAT` | — | never drawn | shown for a moment after a feed |
 *
 * @property key the stable id. Pinned by a test, and kept from the build where the user chose
 *   activities, so the labels and poses keyed on it carry over.
 * @property fuelPerSlot what a slot spent doing it burns, at the slot's end. Never more than the
 *   fuel there is: a titan cannot run below empty.
 * @property weight how likely the titan is to pick it, against the other eligible ones. Zero for
 *   one it never picks.
 * @property minFuel the least fuel it is picked with. [REST] needs none, so an empty titan rests.
 */
enum class TitanActivity(
    val key: String,
    val fuelPerSlot: Int,
    val weight: Int,
    val minFuel: Int,
) {
    REST("rest", fuelPerSlot = 1, weight = 3, minFuel = 0),
    IDLE("idle", fuelPerSlot = 1, weight = 3, minFuel = 1),
    WALK("walk", fuelPerSlot = 2, weight = 3, minFuel = 1),
    SWIM("swim", fuelPerSlot = 3, weight = 2, minFuel = TitanFuel.LOW_BELOW),
    TRAIN("train", fuelPerSlot = 4, weight = 2, minFuel = TitanFuel.LOW_BELOW),
    RUN("run", fuelPerSlot = 4, weight = 2, minFuel = TitanFuel.LOW_BELOW),

    /** Not drawn: what the titan is doing for [com.titan.core.domain.gamification.TitanSimulation.EAT_MILLIS] after a feed. */
    EAT("eat", fuelPerSlot = 0, weight = 0, minFuel = 0),
    ;

    /** Whether the titan can pick this with [fuel] in the tank. */
    fun isPickableWith(fuel: Int): Boolean = weight > 0 && fuel >= minFuel
}

/** The titan's one vital, as figures. Every fuel value is a whole number in `0..`[MAX]. */
object TitanFuel {

    /** A full tank. */
    const val MAX = 100

    /** Under this the titan is hungry: it only does what costs little, and the dock says so. */
    const val LOW_BELOW = 25

    /** What a newly hatched titan starts with. */
    const val START = 80

    /** Whether [fuel] is low. */
    fun isLow(fuel: Int): Boolean = fuel < LOW_BELOW
}

/**
 * Where the simulation starts from: the titan had [fuel] at [at], meals at [at] or later not yet
 * counted. Written when a titan hatches, and moved forward by a feed; see
 * [com.titan.core.domain.gamification.TitanSimulation].
 *
 * @property at epoch millis, UTC.
 */
data class TitanCheckpoint(
    val fuel: Int,
    val at: Long,
)

/** A feed, as the simulation counts it: [fuel] more at [at], epoch millis UTC. */
data class TitanMeal(
    val at: Long,
    val fuel: Int,
)

/**
 * A stretch of time the titan spent on one [activity], from [startedAt] to [endedAt] (epoch
 * millis UTC, end exclusive).
 */
data class TitanBout(
    val activity: TitanActivity,
    val startedAt: Long,
    val endedAt: Long,
)

/**
 * The titan as of one moment: what it has, what it is doing, and what it did.
 *
 * @property fuel what it has now, in `0..`[TitanFuel.MAX].
 * @property activity what it is doing now.
 * @property since when it started doing it, as far back as [recent] looks.
 * @property recent what it did before that, newest first, as far back as
 *   [com.titan.core.domain.gamification.TitanSimulation.RECENT_MILLIS].
 * @property checkpoint a later place to start the same simulation from: running it from there,
 *   with the meals from there on, gives this same answer at this moment and every later one.
 */
data class TitanLife(
    val fuel: Int,
    val activity: TitanActivity,
    val since: Long,
    val recent: List<TitanBout>,
    val checkpoint: TitanCheckpoint,
)
