package com.titan.core.data.repository

import com.titan.core.data.db.dao.AchievementDao
import com.titan.core.data.db.dao.SessionLootClaimDao
import com.titan.core.data.db.dao.SessionPetClaimDao
import com.titan.core.data.db.dao.SessionXpClaimDao
import com.titan.core.data.db.dao.UserProgressDao
import com.titan.core.data.db.entity.AchievementEntity
import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.data.mapper.repaired
import com.titan.core.data.mapper.toDomain
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.model.UnlockedAchievement
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.model.XpAward
import com.titan.core.domain.repository.GamificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth
import javax.inject.Inject

/**
 * The gamification progress, over Room. The curve and the streak rule are passed in as functions and applied inside the
 * transaction.
 */
class GamificationRepositoryImpl @Inject constructor(
    private val userProgressDao: UserProgressDao,
    private val achievementDao: AchievementDao,
    private val sessionXpClaimDao: SessionXpClaimDao,
    private val sessionLootClaimDao: SessionLootClaimDao,
    private val sessionPetClaimDao: SessionPetClaimDao,
) : GamificationRepository {

    override fun observeProgress(): Flow<UserProgress?> = userProgressDao.observe().map { entity -> entity?.toDomain() }

    override suspend fun addXp(
        delta: Int,
        levelForTotalXp: (totalXp: Long) -> Int,
    ): XpAward = addEachXp(listOf(delta), levelForTotalXp).single()

    /** The [repaired] row with each event's XP added in turn; every level comes from [levelForTotalXp]. */
    override suspend fun addEachXp(
        deltas: List<Int>,
        levelForTotalXp: (totalXp: Long) -> Int,
    ): List<XpAward> {
        if (deltas.isEmpty()) return emptyList()
        val awards = mutableListOf<XpAward>()
        userProgressDao.mutate { stored ->
            deltas.fold(stored.repaired()) { current, delta ->
                val total = (current.totalXp + delta).coerceIn(0, XpCalculator.MAX_TOTAL_XP)
                val level = levelForTotalXp(total)
                awards += XpAward(
                    awarded = delta,
                    totalXp = total,
                    previousLevel = levelForTotalXp(current.totalXp),
                    level = level,
                )
                current.copy(totalXp = total, currentLevel = level)
            }
        }
        return awards
    }

    override suspend fun unlockedAchievementIds(): Set<String> = achievementDao.getAllIdsOnce().toSet()

    override fun observeUnlockedAchievements(): Flow<List<UnlockedAchievement>> =
        achievementDao.getAll().map { rows ->
            rows.map { row ->
                UnlockedAchievement(
                    achievementId = row.achievementId,
                    unlockedAt = Instant.ofEpochMilli(row.unlockedAt),
                )
            }
        }

    override suspend fun unlockAchievement(
        achievementId: String,
        unlockedAt: Instant,
    ): Boolean =
        achievementDao.insertIfAbsent(
            AchievementEntity(achievementId = achievementId, unlockedAt = unlockedAt.toEpochMilli()),
        )

    override suspend fun claimSessionXp(sessionId: Long): Boolean = sessionXpClaimDao.claim(sessionId)

    override suspend fun claimSessionLoot(sessionId: Long): Boolean = sessionLootClaimDao.claim(sessionId)

    override suspend fun claimSessionPet(sessionId: Long): Boolean = sessionPetClaimDao.claim(sessionId)

    /** Reads the [repaired] state, hands it to [advance] and stores what it returns, in one transaction. */
    override suspend fun updateStreak(advance: (state: StreakState) -> StreakUpdate): StreakUpdate {
        lateinit var update: StreakUpdate
        userProgressDao.mutate { stored ->
            val current = stored.repaired()
            update = advance(current.toStreakState())
            current.with(update.state)
        }
        return update
    }

    /** The stored state, or a fresh one. Distinct. */
    override fun observeStreak(): Flow<StreakState> =
        userProgressDao.observe().map { it?.repaired()?.toStreakState() ?: StreakState() }.distinctUntilChanged()
}

private fun UserProgressEntity.toStreakState(): StreakState =
    StreakState(
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        lastCountedAt = lastCountedAt?.let(Instant::ofEpochMilli),
        weekSessions = weekSessions,
        weekGoalMet = weekGoalMet,
        protection = StreakProtection(
            remaining = protectionRemaining,
            period = protectionPeriod?.let(YearMonth::parse),
            lastConsumedAt = protectionConsumedAt?.let(Instant::ofEpochMilli),
        ),
    )

/** This row with [state] written over its streak columns. The XP columns are kept. */
private fun UserProgressEntity.with(state: StreakState): UserProgressEntity =
    copy(
        currentStreak = state.currentStreak,
        longestStreak = state.longestStreak,
        lastCountedAt = state.lastCountedAt?.toEpochMilli(),
        weekSessions = state.weekSessions,
        weekGoalMet = state.weekGoalMet,
        protectionRemaining = state.protection.remaining,
        protectionPeriod = state.protection.period?.toString(),
        protectionConsumedAt = state.protection.lastConsumedAt?.toEpochMilli(),
    )
