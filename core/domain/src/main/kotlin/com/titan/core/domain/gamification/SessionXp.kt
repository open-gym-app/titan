package com.titan.core.domain.gamification

import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.model.XpEvent

/** Which [XpEvent]s a finished session has earned. */
object SessionXp {

    /** The most working sets one session pays for. */
    const val MAX_PAID_SETS = 20

    /** The fewest working sets a session needs to pay XP. */
    const val MIN_SETS_FOR_SESSION_XP = 3

    /** The most beaten records one session pays for. */
    const val MAX_PAID_RECORDS = 5

    /**
     * The events [sets] and [beatenRecords] earn, in the order they are banked: the session, then the sets, then the
     * records.
     *
     * @param sets every set of the session, in any state.
     * @param beatenRecords the records the session set that improved on an earlier one; a first-ever figure for an
     *   exercise is not among them (see [XpEvent.PrBroken]).
     */
    fun eventsFor(
        sets: List<WorkoutSet>,
        beatenRecords: List<PersonalRecord>,
    ): List<XpEvent> {
        val paidSets = sets.count(::isPaidSet)

        return buildList {
            if (paidSets >= MIN_SETS_FOR_SESSION_XP) add(XpEvent.SessionFinished)
            repeat(paidSets.coerceAtMost(MAX_PAID_SETS)) { add(XpEvent.SetLogged) }
            beatenRecords.take(MAX_PAID_RECORDS).forEach { add(XpEvent.PrBroken(it.type)) }
        }
    }

    /** Whether [set] is a set that pays: done, not a warm-up, and with some work logged on it. */
    fun isPaidSet(set: WorkoutSet): Boolean =
        set.isCompleted &&
            set.setType != SetType.WARMUP &&
            ((set.reps ?: 0) > 0 || (set.duration ?: 0L) > 0L || (set.distance ?: 0L) > 0L)
}
