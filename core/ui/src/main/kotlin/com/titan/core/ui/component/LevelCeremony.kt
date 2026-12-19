package com.titan.core.ui.component

/**
 * How much ceremony a level is worth.
 *
 * @property kick how far the level number snaps before springing back, as a scale.
 * @property confettiPieces how heavy the burst is at this crossing.
 * @property confettiStyle how the pieces move.
 */
enum class LevelCeremony(
    val kick: Float,
    val confettiPieces: Int,
    val confettiStyle: ConfettiStyle,
) {

    /** Any level: a kick, and confetti falling over the banner. */
    ORDINARY(kick = 1.25f, confettiPieces = 40, confettiStyle = ConfettiStyle.RAIN),

    /** Every fifth level. */
    MILESTONE(kick = 1.45f, confettiPieces = 64, confettiStyle = ConfettiStyle.BURST),
    ;

    companion object {

        /** What [level] is worth. */
        fun of(level: Int): LevelCeremony = if (level > 0 && level % MILESTONE_EVERY == 0) MILESTONE else ORDINARY

        /** How often a level is a milestone. */
        const val MILESTONE_EVERY = 5
    }
}
