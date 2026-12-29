package com.titan.core.domain.time

/** Source of the current wall-clock time in epoch milliseconds UTC. */
fun interface Clock {

    fun nowMillis(): Long

    companion object {
        /** The real clock. */
        val SYSTEM = Clock { System.currentTimeMillis() }
    }
}
