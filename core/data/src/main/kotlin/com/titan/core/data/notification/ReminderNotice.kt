package com.titan.core.data.notification

import android.content.Context
import com.titan.core.data.R
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.navigation.DeepLinks
import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationAction
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationTarget
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.time.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The reminder's notification. The session and the streak are read when it is posted, not when the alarm was set. With a
 * workout in progress the link opens it.
 */
@Singleton
class ReminderNotice @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionRepository: SessionRepository,
    private val gamificationRepository: GamificationRepository,
    private val notifier: Notifier,
    private val clock: Clock,
) {

    /** Posts it now. */
    suspend fun post() {
        val active = sessionRepository.getActive().first()
        val deepLink = when (active) {
            null -> DeepLinks.NEW_SESSION
            else -> DeepLinks.activeSession(active.id)
        }

        notifier.post(
            AppNotification(
                kind = NotificationKind.REMINDERS,
                title = when (active) {
                    null -> context.getString(R.string.reminder_title)
                    else -> context.getString(R.string.reminder_title_in_progress)
                },
                body = body(active),
                deepLink = deepLink,
                actions = listOf(
                    NotificationAction(
                        label = when (active) {
                            null -> context.getString(R.string.reminder_action_start)
                            else -> context.getString(R.string.reminder_action_resume)
                        },
                        target = NotificationTarget.Screen(deepLink),
                    ),
                ),
            ),
        )
    }

    /**
     * The second line: the open workout, or the streak a session today would keep. Only a live streak whose week hasn't
     * met its goal.
     */
    private suspend fun body(active: WorkoutSession?): String {
        if (active != null) {
            return active.name ?: context.getString(R.string.reminder_body_in_progress)
        }

        val streak = gamificationRepository.observeStreak().first()
        return when {
            streak.isOnTheLine() -> context.resources.getQuantityString(
                R.plurals.reminder_body_streak,
                streak.currentStreak,
                streak.currentStreak,
            )

            else -> context.getString(R.string.reminder_body)
        }
    }

    /** Whether the streak is live and this week's goal is still unmet. */
    private fun StreakState.isOnTheLine(): Boolean {
        val now = Instant.ofEpochMilli(clock.nowMillis())
        return currentStreak > 0 &&
            StreakCalculator.isLive(lastCountedAt, weekGoalMet, asOf = now) &&
            !StreakCalculator.isWeekGoalMet(lastCountedAt, weekGoalMet, asOf = now)
    }
}
