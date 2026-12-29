package com.titan.core.domain.model

/**
 * A workout's heart rate as a whole: the average and the highest over the session, in beats per minute, as
 * [WorkoutSession.heartRateAvg] and [WorkoutSession.heartRateMax] store them.
 */
data class SessionHeartRate(
    val average: Int,
    val max: Int,
) {
    init {
        require(average in MIN_BPM..MAX_BPM && max in MIN_BPM..MAX_BPM) {
            "a heart rate must be within $MIN_BPM..$MAX_BPM bpm, was $average and $max"
        }
        require(average <= max) { "an average of $average bpm cannot exceed the highest, $max bpm" }
    }

    companion object {

        /** The lowest heart rate stored. Zero beats a minute was not measured; that is null. */
        const val MIN_BPM = 1

        /** The highest heart rate stored, 300 beats a minute. */
        const val MAX_BPM = 300

        /**
         * The two figures a read handed over as one heart rate, or null when they cannot be one: outside the bounds, or
         * an average above the highest.
         */
        fun of(
            averageBpm: Long,
            maxBpm: Long,
        ): SessionHeartRate? {
            val bounds = MIN_BPM.toLong()..MAX_BPM.toLong()
            if (averageBpm !in bounds || maxBpm !in bounds || averageBpm > maxBpm) return null
            return SessionHeartRate(average = averageBpm.toInt(), max = maxBpm.toInt())
        }
    }
}
