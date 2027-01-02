package com.titan.core.domain.fake

import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.model.UnlockedAchievement
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.model.XpAward
import com.titan.core.domain.repository.GamificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** The progress row, in memory. */
class FakeGamificationRepository(initialXp: Long = 0L) : GamificationRepository {

    var totalXp: Long = initialXp
        private set

    /** The streak row, such as it is. */
    private val streak = MutableStateFlow(StreakState())

    val streakWeeks: Int get() = streak.value.currentStreak

    val lastCountedAt: Instant? get() = streak.value.lastCountedAt

    /** What is left of the protection allowance, as stored. */
    val protection: StreakProtection get() = streak.value.protection

    /** The level last written beside [totalXp] — the column, not a derivation. */
    var currentLevel: Int = XpCalculator.FIRST_LEVEL
        private set

    /** Whether anything has ever been written. */
    private var written = false

    /** The best [streakWeeks] ever reached, as the real row keeps it. */
    val longestStreak: Int get() = streak.value.longestStreak

    /** Bumped by every write; re-emits [observeUnlockedAchievements]. */
    private val revision = MutableStateFlow(0)

    /** Sessions whose XP has been claimed. */
    private val xpClaims = mutableSetOf<Long>()

    /** The same, for the roll: a separate set. */
    private val lootClaims = mutableSetOf<Long>()
    private val petClaims = mutableSetOf<Long>()

    /** Thrown instead of banking, writing or reading, when set. */
    var addXpFailure: Throwable? = null

    var streakFailure: Throwable? = null

    var achievementFailure: Throwable? = null

    /** Every award granted, oldest first. */
    val awards = mutableListOf<XpAward>()

    private val unlocked = mutableMapOf<String, Instant>()

    /** What has been unlocked, and when — the `achievement` table, such as it is. */
    val unlockedAchievements: Map<String, Instant> get() = unlocked.toMap()

    /** The row as a screen reads it, or null while nothing has been written. */
    override fun observeProgress(): Flow<UserProgress?> = flow { emit(stored()) }

    /** The row as it stands, or null while nothing has ever been written to it. */
    private fun stored(): UserProgress? =
        if (!written) {
            null
        } else {
            UserProgress(
                totalXp = totalXp,
                level = currentLevel,
                currentStreak = streakWeeks,
                longestStreak = longestStreak,
                lastCountedAt = lastCountedAt,
                weekGoalMet = streak.value.weekGoalMet,
            )
        }

    override suspend fun addXp(
        delta: Int,
        levelForTotalXp: (totalXp: Long) -> Int,
    ): XpAward {
        addXpFailure?.let { throw it }
        val previousLevel = levelForTotalXp(totalXp)
        totalXp += delta
        currentLevel = levelForTotalXp(totalXp)
        written = true
        revision.value++
        return XpAward(
            awarded = delta,
            totalXp = totalXp,
            previousLevel = previousLevel,
            level = levelForTotalXp(totalXp),
        ).also(awards::add)
    }

    override suspend fun addEachXp(
        deltas: List<Int>,
        levelForTotalXp: (totalXp: Long) -> Int,
    ): List<XpAward> = deltas.map { addXp(it, levelForTotalXp) }

    override suspend fun unlockedAchievementIds(): Set<String> {
        achievementFailure?.let { throw it }
        return unlocked.keys.toSet()
    }

    override suspend fun unlockAchievement(
        achievementId: String,
        unlockedAt: Instant,
    ): Boolean {
        val wrote = unlocked.putIfAbsent(achievementId, unlockedAt) == null
        if (wrote) revision.value++
        return wrote
    }

    override suspend fun claimSessionXp(sessionId: Long): Boolean = xpClaims.add(sessionId)

    override suspend fun claimSessionLoot(sessionId: Long): Boolean = lootClaims.add(sessionId)

    override suspend fun claimSessionPet(sessionId: Long): Boolean = petClaims.add(sessionId)

    override suspend fun updateStreak(advance: (state: StreakState) -> StreakUpdate): StreakUpdate {
        streakFailure?.let { throw it }
        val update = advance(streak.value)
        streak.value = update.state
        written = true
        revision.value++
        return update
    }

    override fun observeStreak(): Flow<StreakState> = streak.asStateFlow()

    /**
     * Seeds a streak already on file, as a user with history would have: [weeks] met, the last of them the week
     * [lastCountedAt] falls in.
     */
    fun seedStreak(
        weeks: Int,
        lastCountedAt: Instant,
        protection: StreakProtection = StreakProtection(),
    ) {
        streak.value = StreakState(
            currentStreak = weeks,
            longestStreak = weeks,
            lastCountedAt = lastCountedAt,
            weekSessions = 1,
            weekGoalMet = true,
            protection = protection,
        )
        written = true
        revision.value++
    }

    override fun observeUnlockedAchievements(): Flow<List<UnlockedAchievement>> =
        revision.map {
            unlocked
                .map { (id, at) -> UnlockedAchievement(achievementId = id, unlockedAt = at) }
                .sortedWith(compareBy({ it.unlockedAt }, { it.achievementId }))
        }
}
