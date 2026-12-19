package com.titan.core.domain.random

import kotlin.random.Random

/** Source of uniformly distributed random integers. */
fun interface RandomSource {

    /**
     * A value in `0 until bound`, every value equally likely.
     *
     * @param bound the exclusive upper bound, at least 1.
     */
    fun nextInt(bound: Int): Int

    companion object {

        /** The real thing: `kotlin.random.Random`'s default generator, unseeded. */
        val SYSTEM = RandomSource { bound -> Random.nextInt(bound) }
    }
}
