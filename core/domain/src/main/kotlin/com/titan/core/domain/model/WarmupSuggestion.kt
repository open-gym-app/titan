package com.titan.core.domain.model

/**
 * What to do before the workout and what to do after it.
 *
 * @property warmup the dynamic movements to do first, in the order suggested.
 * @property rampUp the ramp-up sets for [rampUpExerciseId], lightest first, every one of them [SetType.WARMUP].
 * @property rampUpExerciseId the catalogue exercise [rampUp] belongs to, or null when there are no ramp-up sets.
 * @property rampUpSessionExerciseId the `session_exercise` row [rampUp] is written into, or null when there are no
 *   ramp-up sets.
 * @property cooldown the static stretches to do afterwards, in the order suggested.
 * @property includeGeneralNote whether the card should also say "five minutes of easy cardio".
 */
data class WarmupSuggestion(
    val warmup: List<MobilityExercise> = emptyList(),
    val rampUp: List<PlannedSet> = emptyList(),
    val rampUpExerciseId: Long? = null,
    val rampUpSessionExerciseId: Long? = null,
    val cooldown: List<MobilityExercise> = emptyList(),
    val includeGeneralNote: Boolean = false,
) {
    init {
        require(rampUp.isEmpty() == (rampUpExerciseId == null)) {
            "ramp-up sets and the exercise they belong to travel together, had " +
                "${rampUp.size} set(s) and exercise $rampUpExerciseId"
        }
        require(rampUp.isEmpty() == (rampUpSessionExerciseId == null)) {
            "ramp-up sets and the session row they belong to travel together, had " +
                "${rampUp.size} set(s) and session exercise $rampUpSessionExerciseId"
        }
        require(rampUp.all { it.setType == SetType.WARMUP }) {
            "every ramp-up set is a warm-up set, had ${rampUp.map(PlannedSet::setType)}"
        }
    }

    /** Whether there is a warm-up to show. */
    val hasWarmup: Boolean get() = warmup.isNotEmpty()

    /** Whether there is anything at all to propose after it. */
    val hasCooldown: Boolean get() = cooldown.isNotEmpty()

    companion object {

        /** How many muscle groups a session has to reach for the general note to be added. */
        const val GENERAL_NOTE_MUSCLE_GROUPS: Int = 2
    }
}
