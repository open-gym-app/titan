package com.titan.core.data.notification

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.fake.aSession
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationTarget
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.time.Clock
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant

/** The reminder going off: what it says, where it leads, and the alarm it sets behind itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderBroadcastsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notifier = RecordingNotifier()
    private val scheduler = RecordingReminderScheduler()

    private val sessions = mockk<SessionRepository>()
    private val gamification = mockk<GamificationRepository>()

    private val armed = ArmedReminder(context, Dispatchers.Unconfined)

    private val broadcasts = ReminderBroadcasts(
        notice = ReminderNotice(context, sessions, gamification, notifier, Clock { NOW }),
        armed = armed,
        scheduler = scheduler,
        clock = Clock { NOW },
    )

    @Test
    fun `a reminder falling due says it is time to train and links to the setup flow`() =
        runTest {
            given()

            broadcasts.handle(due())

            val note = notifier.showing!!
            assertEquals(NotificationKind.REMINDERS, note.kind)
            assertEquals("Time to train", note.title)
            assertEquals("titan://session/new", note.deepLink)
        }

    @Test
    fun `the button goes to the same screen the notification itself does`() =
        runTest {
            given()

            broadcasts.handle(due())

            assertEquals(
                listOf(NotificationTarget.Screen("titan://session/new")),
                notifier.showing!!.actions.map { it.target },
            )
        }

    @Test
    fun `an invitation is not something the user cannot dismiss`() =
        runTest {
            given()

            broadcasts.handle(due())

            assertEquals(false, notifier.showing!!.ongoing)
        }

    @Test
    fun `a live streak is what the second line is about`() =
        runTest {
            given(streak = StreakState(currentStreak = 12, lastCountedAt = YESTERDAY, weekGoalMet = true))

            broadcasts.handle(due())

            assertEquals("12-week streak on the line. Keep it.", notifier.showing!!.body)
        }

    @Test
    fun `a streak that has already lapsed is not mentioned`() =
        runTest {
            given(streak = StreakState(currentStreak = 12, lastCountedAt = LAST_MONTH, weekGoalMet = true))

            broadcasts.handle(due())

            assertEquals(PLAIN_INVITATION, notifier.showing!!.body)
        }

    @Test
    fun `a streak whose week has already met its goal is not on the line`() =
        runTest {
            given(streak = StreakState(currentStreak = 12, lastCountedAt = AN_HOUR_AGO, weekGoalMet = true))

            broadcasts.handle(due())

            assertEquals(PLAIN_INVITATION, notifier.showing!!.body)
        }

    @Test
    fun `a user with no streak history gets the plain invitation`() =
        runTest {
            given()

            broadcasts.handle(due())

            assertEquals(PLAIN_INVITATION, notifier.showing!!.body)
        }

    @Test
    fun `a reminder during a session leads back into that session instead`() =
        runTest {
            given(active = session(name = "Push day"))

            broadcasts.handle(due())

            val note = notifier.showing!!
            assertEquals("titan://session/active/7", note.deepLink)
            assertEquals(
                listOf(NotificationTarget.Screen("titan://session/active/7")),
                note.actions.map { it.target },
            )
        }

    @Test
    fun `and says something else, because nobody mid-session needs telling to train`() =
        runTest {
            given(active = session(name = "Push day"))

            broadcasts.handle(due())

            val note = notifier.showing!!
            assertEquals("Finish what you started", note.title)
            assertEquals("Push day", note.body)
        }

    @Test
    fun `a session started empty and never named still gets a body`() =
        runTest {
            given(active = session(name = null))

            broadcasts.handle(due())

            assertEquals("Your workout is still open.", notifier.showing!!.body)
        }

    @Test
    fun `firing re-arms the whole schedule rather than the day that fired`() =
        runTest {
            given()

            broadcasts.handle(due())

            assertEquals(1, scheduler.syncs)
        }

    @Test
    fun `a reminder that fired is not left to be shown again as missed`() =
        runTest {
            given()
            armed.set(NOW)

            broadcasts.handle(due())

            assertNull(armed.get())
        }

    @Test
    fun `a reminder a sync has already shown is not shown again when its alarm arrives`() =
        runTest {
            given()
            armed.set(NOW + 1)

            broadcasts.handle(due())

            assertNull(notifier.showing)
            assertEquals(1, scheduler.syncs)
        }

    @Test
    fun `a scheduler that refuses does not swallow the reminder`() =
        runTest {
            given()
            scheduler.failure = IllegalStateException("the store is unreadable")

            broadcasts.handle(due())

            assertEquals("Time to train", notifier.showing?.title)
        }

    @Test
    fun `an intent this build does not understand says nothing and schedules nothing`() =
        runTest {
            broadcasts.handle(Intent("com.example.SOMETHING_ELSE"))

            assertNull(notifier.showing)
            assertEquals(0, scheduler.syncs)
        }

    /** The two reads the reminder makes, answered. */
    private fun given(
        active: WorkoutSession? = null,
        streak: StreakState = StreakState(),
    ) {
        every { sessions.getActive() } returns flowOf(active)
        every { gamification.observeStreak() } returns flowOf(streak)
    }

    /** A workout in progress. */
    private fun session(name: String?): WorkoutSession = aSession(id = 7, name = name, createdAt = NOW)

    /** Monday's alarm going off, as the receiver would be handed it. */
    private fun due(): Intent = reminderBroadcast(context, DayOfWeek.MONDAY)

    private companion object {
        /** A Monday evening. */
        val NOW: Long = Instant.parse("2026-04-27T18:00:00Z").toEpochMilli()

        val YESTERDAY: Instant = Instant.ofEpochMilli(NOW).minus(Duration.ofDays(1))

        val LAST_MONTH: Instant = Instant.ofEpochMilli(NOW).minus(Duration.ofDays(40))

        /** Earlier the same Monday. */
        val AN_HOUR_AGO: Instant = Instant.ofEpochMilli(NOW).minus(Duration.ofHours(1))

        const val PLAIN_INVITATION = "Get it logged. It only counts if you write it down."

        init {
            check(StreakCalculator.isLive(YESTERDAY, weekGoalMet = true, asOf = Instant.ofEpochMilli(NOW)))
            check(!StreakCalculator.isLive(LAST_MONTH, weekGoalMet = true, asOf = Instant.ofEpochMilli(NOW)))
        }
    }
}
