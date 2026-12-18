package com.titan.core.domain.gamification

import com.titan.core.domain.model.BranchScores
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetLean
import com.titan.core.domain.model.PetStat
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TrainedSession
import com.titan.core.domain.model.WorkoutActivity
import java.time.Duration
import kotlin.math.max

/**
 * Which [PetBranch] a pet's training picks, and whether it was steadfast: the two decisions its
 * evolution stores, as pure functions over the sessions it trained through.
 *
 * ### The signal is minutes, by kind of training
 *
 * Every finished session in the [WINDOW] before the moment the pet reaches the branch stage (or
 * since its hatch, when that is shorter) adds its minutes, held to [SESSION_CAP], to one bucket
 * per [PetBranch]:
 *
 * - by what the session was ([WorkoutActivity], [branchOf]) — lifting is [PetBranch.POWER],
 *   cardio and interval training [PetBranch.ENGINE], stretching, yoga and pilates
 *   [PetBranch.FLOW];
 * - **split by its paid sets** when that says nothing — an [WorkoutActivity.OTHER] session — or
 *   when its paid sets span more than one kind of exercise: each [PetStat] takes the share of the
 *   minutes its sets are of the session's. A session with neither (imported, with no sets) adds
 *   nothing, because nothing says what it was;
 * - **never split when it was one kind of cardio**: a long run is a single set, so the stretches
 *   and plyometrics Titan suggests around it would outnumber it, and [WorkoutActivity.of] already
 *   reads them as its warm-up.
 *
 * [PetBranch.FLOW]'s minutes count [FLOW_WEIGHT] times: a stretching session is shorter than a run
 * or a lifting session for the same commitment, and unweighted it would almost never win.
 *
 * ### A near tie goes to the latest session
 *
 * When another score is within [TIE_SHARE_PERCENT] of the highest, the pick is whichever of the
 * tied buckets the most recent session added most to: what the user has been doing lately
 * settles a mix. A latest session that added to none of them leaves the highest.
 *
 * ### An empty window reads the pet's lifetime
 *
 * With no minutes in the window, the pet's [PetStats] decide, each paid set counted as a minute
 * of its kind and mobility weighted as above; with no stats either, the pick is
 * [PetBranch.POWER], the dumbbell titan's own way.
 */
object PetBranchRules {

    /** How far back the branch signal reads from the moment the pet reaches the stage. */
    val WINDOW: Duration = Duration.ofDays(42)

    /** The most one session counts for, so one long hike does not outweigh six weeks of lifting. */
    const val SESSION_CAP_MINUTES = 120

    /** How much a minute of mobility work counts, against a minute of anything else. A tunable. */
    const val FLOW_WEIGHT = 1.5

    /** How close the top two scores must be, in percent of the top one, to count as a tie. */
    const val TIE_SHARE_PERCENT = 5

    /** The share of the weeks since its hatch a pet must have trained in to be steadfast. */
    const val STEADFAST_PERCENT = 75

    /** The level from which a pet shows which way it is leaning, before it branches. */
    const val LEAN_FROM_LEVEL = 20

    private val WEEK = Duration.ofDays(7).toMillis()

    /** The branch [activity] counts toward, or null for [WorkoutActivity.OTHER], which is split. */
    fun branchOf(activity: WorkoutActivity): PetBranch? =
        when (activity) {
            WorkoutActivity.STRENGTH_TRAINING,
            WorkoutActivity.WEIGHTLIFTING,
            WorkoutActivity.CALISTHENICS,
            -> PetBranch.POWER

            WorkoutActivity.STRETCHING,
            WorkoutActivity.YOGA,
            WorkoutActivity.PILATES,
            -> PetBranch.FLOW

            WorkoutActivity.HIGH_INTENSITY_INTERVAL_TRAINING,
            WorkoutActivity.RUNNING,
            WorkoutActivity.WALKING,
            WorkoutActivity.HIKING,
            WorkoutActivity.BIKING,
            WorkoutActivity.SWIMMING,
            WorkoutActivity.ROWING,
            WorkoutActivity.ELLIPTICAL,
            WorkoutActivity.STAIR_CLIMBING,
            WorkoutActivity.SKATING,
            -> PetBranch.ENGINE

            WorkoutActivity.OTHER -> null
        }

    /** The branch [stat]'s sets count toward when a session is split. */
    fun branchOf(stat: PetStat): PetBranch =
        when (stat) {
            PetStat.STRENGTH -> PetBranch.POWER
            PetStat.ENDURANCE -> PetBranch.ENGINE
            PetStat.MOBILITY -> PetBranch.FLOW
        }

    /** The scores [sessions] add up to, whatever their dates: the caller has already windowed them. */
    fun scores(sessions: List<TrainedSession>): BranchScores =
        sessions.fold(BranchScores.ZERO) { total, session -> total + scoreOf(session) }

    /**
     * The branch [sessions] pick, the session finished last deciding a near tie.
     *
     * @param sessions the sessions in the window, in any order.
     * @param lifetime the pet's stats, read only when the window holds no minutes: each paid set
     *   counts as a minute of its kind, mobility weighted as above.
     */
    fun pick(
        sessions: List<TrainedSession>,
        lifetime: PetStats,
    ): PetBranch = lean(sessions, lifetime).toward

    /**
     * Which way [sessions] lean, and the scores that say so: what [pick] would answer, with the
     * window's scores — or, for an empty window, the [lifetime] ones it read instead.
     */
    fun lean(
        sessions: List<TrainedSession>,
        lifetime: PetStats,
    ): PetLean {
        val windowed = scores(sessions)
        return if (windowed.sum > 0.0) {
            PetLean(windowed, toward(windowed, sessions))
        } else {
            lifetimeScores(lifetime).let { PetLean(it, toward(it, latest = emptyList())) }
        }
    }

    /** The top of [total], a near tie going to the bucket the latest of [latest] added most to. */
    private fun toward(
        total: BranchScores,
        latest: List<TrainedSession>,
    ): PetBranch {
        val top = PetBranch.entries.maxBy(total::get)
        if (total[top] <= 0.0) return PetBranch.POWER
        if (latest.isEmpty()) return top
        val tied = PetBranch.entries.filter { total[top] - total[it] <= total[top] * TIE_SHARE_PERCENT / PERCENT }
        if (tied.size == 1) return top
        val last = scoreOf(latest.maxBy(TrainedSession::completedAt))
        return tied.maxBy(last::get).takeIf { last[it] > 0.0 } ?: top
    }

    /**
     * Whether a pet hatched at [hatchedAt] trained in at least [STEADFAST_PERCENT] of the weeks
     * from then to [until], given when each of its sessions finished. A week is seven days counted
     * from the hatch; the week [until] falls in counts, so a pet a day old that trained is
     * steadfast and one that did not is not.
     */
    fun isSteadfast(
        hatchedAt: Long,
        until: Long,
        finishedAt: List<Long>,
    ): Boolean {
        val weeks = max(1L, (until - hatchedAt) / WEEK + 1)
        val trained = finishedAt.filter { it in hatchedAt..until }.map { (it - hatchedAt) / WEEK }.toSet().size
        return trained * PERCENT.toLong() >= weeks * STEADFAST_PERCENT
    }

    /** [stats] as scores: a paid set a minute, mobility weighted, for a window with no minutes. */
    private fun lifetimeScores(stats: PetStats): BranchScores =
        PetStat.entries.fold(BranchScores.ZERO) { scores, stat -> scores.plus(branchOf(stat), stats[stat].toDouble()) }
            .let { it.copy(flow = it.flow * FLOW_WEIGHT) }

    /** What one session adds to each bucket. */
    private fun scoreOf(session: TrainedSession): BranchScores {
        val minutes = session.minutes.coerceIn(0, SESSION_CAP_MINUTES).toDouble()
        val sets = session.paidSets
        val kinds = PetStat.entries.count { sets[it] > 0 }
        val whole = branchOf(session.activity)
        val raw = when {
            whole == PetBranch.ENGINE || (whole != null && kinds <= 1) -> BranchScores.ZERO.plus(whole, minutes)

            kinds == 0 -> BranchScores.ZERO

            else -> {
                val all = PetStat.entries.sumOf { sets[it] }.toDouble()
                PetStat.entries.fold(BranchScores.ZERO) { scores, stat ->
                    scores.plus(branchOf(stat), minutes * sets[stat] / all)
                }
            }
        }
        return raw.copy(flow = raw.flow * FLOW_WEIGHT)
    }

    private const val PERCENT = 100
}
