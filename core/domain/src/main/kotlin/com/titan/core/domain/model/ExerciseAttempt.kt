package com.titan.core.domain.model

/**
 * One session's worth of one exercise — what a lifter means by "last time I benched".
 *
 * @property sessionId the session it was performed in.
 * @property finishedAt when that session was closed out, epoch millis.
 * @property sets completed working sets.
 * @property volume `weight × reps` over those sets, in milligram-reps.
 * @property timedSeconds the sets' `duration` summed, in seconds.
 * @property distance the sets' `distance` summed, in centimetres.
 * @property topSet the heaviest set of the attempt, ties going to the one that got more reps out of the weight, then
 *   the one that went further, then the one that lasted longer.
 * @property firstSetAt the earliest set stamp of the attempt, epoch millis.
 */
data class ExerciseAttempt(
    val sessionId: Long,
    val finishedAt: Long,
    val sets: Int,
    val volume: Long,
    val timedSeconds: Long = 0,
    val distance: Long = 0,
    val topSet: AttemptSet?,
    val firstSetAt: Long,
)

/**
 * The set an attempt is quoted by: `80 kg × 5`, `× 12`, `5 km · 27:14`, `1:30`.
 *
 * @property weight milligrams, or null for a bodyweight movement.
 * @property reps how many, or null for a set measured by time or distance.
 * @property duration seconds, or null for a set not measured in time.
 * @property distance centimetres, or null for a set that covered no ground.
 */
data class AttemptSet(
    val weight: Long?,
    val reps: Int?,
    val duration: Long? = null,
    val distance: Long? = null,
)
