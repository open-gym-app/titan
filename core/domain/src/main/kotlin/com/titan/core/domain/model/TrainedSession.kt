package com.titan.core.domain.model

/**
 * One finished session as a pet's evolution reads it: when, how long, what kind, and what it paid.
 *
 * @property sessionId the session's row id.
 * @property completedAt when it finished, epoch millis.
 * @property minutes how long it ran, start to finish.
 * @property activity what it was — Health Connect's word for an imported one, its exercises'
 *   otherwise ([WorkoutActivity.of]).
 * @property gain what it pays a pet: its paid sets, per stat, are what splits a mixed session.
 */
data class TrainedSession(
    val sessionId: Long,
    val completedAt: Long,
    val minutes: Int,
    val activity: WorkoutActivity,
    val gain: PetGain,
) {

    /** The session's paid sets, counted per stat they grow. */
    val paidSets: PetStats get() = gain.stats
}

/**
 * How strongly a pet's training leans each way, in weighted minutes — see
 * [com.titan.core.domain.gamification.PetBranchRules].
 */
data class BranchScores(
    val power: Double,
    val engine: Double,
    val flow: Double,
) {

    /** Every bucket together. */
    val sum: Double get() = power + engine + flow

    /** The score of [branch]. */
    operator fun get(branch: PetBranch): Double =
        when (branch) {
            PetBranch.POWER -> power
            PetBranch.ENGINE -> engine
            PetBranch.FLOW -> flow
        }

    /** These scores with [minutes] added to [branch]. */
    fun plus(
        branch: PetBranch,
        minutes: Double,
    ): BranchScores =
        when (branch) {
            PetBranch.POWER -> copy(power = power + minutes)
            PetBranch.ENGINE -> copy(engine = engine + minutes)
            PetBranch.FLOW -> copy(flow = flow + minutes)
        }

    operator fun plus(other: BranchScores): BranchScores =
        BranchScores(power + other.power, engine + other.engine, flow + other.flow)

    companion object {
        val ZERO = BranchScores(0.0, 0.0, 0.0)
    }
}

/**
 * Which way a pet that has not branched yet is leaning: the branch it would take if it reached
 * the branch stage now, and the scores that pick it.
 *
 * @property scores the minutes trained by kind in the window, mobility weighted — or, with none,
 *   the lifetime stats read in their place.
 * @property toward the branch those scores pick, a near tie settled by the latest session.
 */
data class PetLean(
    val scores: BranchScores,
    val toward: PetBranch,
)
