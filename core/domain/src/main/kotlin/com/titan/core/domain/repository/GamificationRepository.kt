package com.titan.core.domain.repository

import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.model.UnlockedAchievement
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.model.XpAward
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** The progress the gamification features accumulate. */
interface GamificationRepository {

    /** Where the user stands, re-emitted whenever any of it changes — or null while nothing has ever been banked. */
    fun observeProgress(): Flow<UserProgress?>

    /**
     * Adds [delta] points to the lifetime total and returns what that award did. The read, the addition and
     * the write are one atomic operation.
     *
     * @param delta the points to add, never negative.
     */
    suspend fun addXp(
        delta: Int,
        levelForTotalXp: (totalXp: Long) -> Int,
    ): XpAward

    /** [addXp] for each of [deltas] in turn, as one atomic operation. */
    suspend fun addEachXp(
        deltas: List<Int>,
        levelForTotalXp: (totalXp: Long) -> Int,
    ): List<XpAward>

    /** The ids of every achievement the user has already unlocked, the latest write included. */
    suspend fun unlockedAchievementIds(): Set<String>

    /** Every achievement the user holds, earliest first, as it changes. */
    fun observeUnlockedAchievements(): Flow<List<UnlockedAchievement>>

    /**
     * Records [achievementId] as unlocked at [unlockedAt], and returns whether this call is what unlocked it. An
     * achievement already on file is left as it is.
     */
    suspend fun unlockAchievement(
        achievementId: String,
        unlockedAt: Instant,
    ): Boolean

    /** Claims the right to award [sessionId]'s XP, and returns whether this call claimed it. */
    suspend fun claimSessionXp(sessionId: Long): Boolean

    /**
     * Claims the right to roll [sessionId]'s loot, and returns whether this call claimed it.
     */
    suspend fun claimSessionLoot(sessionId: Long): Boolean

    /**
     * Claims the right to grow the active pet from [sessionId], once ever.
     *
     * @return true the first time it is asked about a session, false every time after.
     */
    suspend fun claimSessionPet(sessionId: Long): Boolean

    /**
     * Applies one finished session to the stored streak, and returns where that left it.
     *
     * @param advance the transition, given the state on file, or [StreakState]'s defaults. Must be pure and not read
     *   the store.
     */
    suspend fun updateStreak(advance: (state: StreakState) -> StreakUpdate): StreakUpdate

    /**
     * The stored streak state as it changes — the streak, the best one ever held, where the week in progress stands
     * against its goal, and what is left of this month's protection allowance.
     */
    fun observeStreak(): Flow<StreakState>
}
