package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.StreakProtection

/**
 * The user's gamification progress. One row, pinned by the `CHECK` in [CREATE_TABLE_SQL]; the defaults are what a user
 * who has never trained has.
 *
 * @property id always [SINGLE_ROW_ID]; see above.
 * @property totalXp lifetime points, only ever added to — nothing in the app spends XP.
 * @property currentLevel the level [totalXp] buys, always written from the curve in [XpCalculator].
 * @property currentStreak consecutive weeks that met the weekly goal, per
 *   [com.titan.core.domain.gamification.StreakCalculator].
 * @property longestStreak the best [currentStreak] ever held, which a reset does not lower.
 * @property lastCountedAt when the last session that counted towards the streak finished, in epoch milliseconds, or
 *   null for a user with no streak history.
 * @property weekSessions the sessions counted in the week [lastCountedAt] falls in.
 * @property weekGoalMet whether that week has met its goal, and.
 * @property protectionRemaining streak protections left in [protectionPeriod].
 * @property protectionPeriod the month [protectionRemaining] belongs to, as `YYYY-MM` (`YearMonth.toString()`), or null
 *   for an allowance nothing has ever touched.
 * @property protectionConsumedAt when a protection was last spent, in epoch milliseconds, or null if none ever has
 *   been.
 */
@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = SINGLE_ROW_ID,
    @ColumnInfo(name = "total_xp")
    val totalXp: Long = 0,
    @ColumnInfo(name = "current_level")
    val currentLevel: Int = XpCalculator.FIRST_LEVEL,
    @ColumnInfo(name = "current_streak")
    val currentStreak: Int = 0,
    @ColumnInfo(name = "longest_streak")
    val longestStreak: Int = 0,
    @ColumnInfo(name = "last_counted_at")
    val lastCountedAt: Long? = null,
    @ColumnInfo(name = "week_sessions")
    val weekSessions: Int = 0,
    @ColumnInfo(name = "week_goal_met")
    val weekGoalMet: Boolean = false,
    @ColumnInfo(name = "protection_remaining")
    val protectionRemaining: Int = StreakProtection.MONTHLY_ALLOWANCE,
    @ColumnInfo(name = "protection_period")
    val protectionPeriod: String? = null,
    @ColumnInfo(name = "protection_consumed_at")
    val protectionConsumedAt: Long? = null,
) {

    companion object {

        const val SINGLE_ROW_ID = 1

        /**
         * The statement Room generates, plus the `CHECK` that pins the single row. Its columns must match the entity's.
         */
        const val CREATE_TABLE_SQL: String =
            "CREATE TABLE IF NOT EXISTS `user_progress` (" +
                "`id` INTEGER NOT NULL, " +
                "`total_xp` INTEGER NOT NULL, " +
                "`current_level` INTEGER NOT NULL, " +
                "`current_streak` INTEGER NOT NULL, " +
                "`longest_streak` INTEGER NOT NULL, " +
                "`last_counted_at` INTEGER, " +
                "`week_sessions` INTEGER NOT NULL, " +
                "`week_goal_met` INTEGER NOT NULL, " +
                "`protection_remaining` INTEGER NOT NULL, " +
                "`protection_period` TEXT, " +
                "`protection_consumed_at` INTEGER, " +
                "PRIMARY KEY(`id`), " +
                "CHECK (`id` = $SINGLE_ROW_ID))"
    }
}
