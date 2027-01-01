package com.titan.core.data.notification

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.titan.core.data.file.AtomicDocument
import com.titan.core.domain.fake.FakeGamificationRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone

/** The reminder as the operating system keeps it: up to seven standing alarms. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidReminderSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarms: AlarmManager = context.getSystemService(AlarmManager::class.java)
    private val preferences = FakeUserPreferencesRepository(ON_MWF_AT_SIX)

    private var now = MONDAY_MORNING
    private val clock = Clock { now }
    private val notifier = RecordingNotifier()
    private val sessions = FakeSessionRepository()

    private val scheduler = scheduler()

    /** A scheduler as a new process builds it. */
    private fun scheduler(sessions: SessionRepository = this.sessions) =
        AndroidReminderScheduler(
            context,
            preferences,
            clock,
            ArmedReminder(context, Dispatchers.Unconfined),
            ReminderNotice(context, sessions, FakeGamificationRepository(), notifier, clock),
        )

    private var systemZone: TimeZone = TimeZone.getDefault()

    /** The scheduler resolves the schedule against `ZoneId.systemDefault()`. */
    @Before
    fun pinTimeZone() {
        systemZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(PARIS))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(systemZone)
    }

    @Test
    fun `an enabled schedule arms one alarm per chosen day`() =
        runTest {
            scheduler.sync()

            assertEquals(3, scheduledAlarms().size)
        }

    @Test
    fun `each alarm is set for that day's own next occurrence`() =
        runTest {
            scheduler.sync()

            assertEquals(
                listOf(
                    at(MONDAY, 18, 0),
                    at(MONDAY.plusDays(2), 18, 0),
                    at(MONDAY.plusDays(4), 18, 0),
                ),
                scheduledAlarms().map { it.triggerAtMs }.sorted(),
            )
        }

    @Test
    fun `clearing a day takes its alarm down and leaves the others standing`() =
        runTest {
            scheduler.sync()

            preferences.setReminderDay(DayOfWeek.WEDNESDAY, enabled = false)
            scheduler.sync()

            assertEquals(
                listOf(at(MONDAY, 18, 0), at(MONDAY.plusDays(4), 18, 0)),
                scheduledAlarms().map { it.triggerAtMs }.sorted(),
            )
        }

    @Test
    fun `turning the reminder off cancels every pending alarm`() =
        runTest {
            scheduler.sync()

            preferences.setNotificationEnabled(NotificationKind.REMINDERS, enabled = false)
            scheduler.sync()

            assertEquals(emptyList<Long>(), scheduledAlarms().map { it.triggerAtMs })
        }

    @Test
    fun `a schedule with no days left arms nothing, without turning the switch off`() =
        runTest {
            DayOfWeek.entries.forEach { preferences.setReminderDay(it, enabled = false) }

            scheduler.sync()

            assertEquals(emptyList<Long>(), scheduledAlarms().map { it.triggerAtMs })
        }

    @Test
    fun `syncing twice does not double the alarms`() =
        runTest {
            scheduler.sync()
            scheduler.sync()

            assertEquals(3, scheduledAlarms().size)
        }

    @Test
    fun `a rescheduled day moves rather than joining what was there`() =
        runTest {
            scheduler.sync()

            preferences.setReminderTime(LocalTime.of(7, 0))
            scheduler.sync()

            assertEquals(
                listOf(
                    at(MONDAY.plusDays(2), 7, 0),
                    at(MONDAY.plusDays(4), 7, 0),
                    at(MONDAY.plusWeeks(1), 7, 0),
                ),
                scheduledAlarms().map { it.triggerAtMs }.sorted(),
            )
        }

    @Test
    fun `a reminder the phone was off for is shown once, when it is back on the same day`() =
        runTest {
            scheduler.sync()
            now = at(MONDAY, 20, 30)

            scheduler().sync()
            assertEquals("Time to train", notifier.showing?.title)
            assertEquals(at(MONDAY.plusDays(2), 18, 0), scheduledAlarms().minOf { it.triggerAtMs })

            notifier.cancel(NotificationKind.REMINDERS)
            scheduler().sync()
            assertNull(notifier.showing)
        }

    @Test
    fun `a missed reminder is shown once even when the next one can't be stored`() =
        runTest {
            scheduler.sync()
            now = at(MONDAY, 20, 30)
            // A directory where the scratch file goes makes every write fail.
            val scratch = File(context.noBackupFilesDir, ArmedReminder.DOCUMENT_NAME + AtomicDocument.SCRATCH_SUFFIX)
            assertTrue(File(scratch, "blocked").mkdirs())

            scheduler().sync()
            scheduler().sync()

            assertEquals(1, notifier.posted.size)
        }

    @Test
    fun `a missed reminder is shown even when the caller is cancelled meanwhile`() =
        runTest {
            scheduler.sync()
            now = at(MONDAY, 20, 30)
            lateinit var caller: Job
            val cancelling = object : SessionRepository by sessions {
                override fun getActive() =
                    sessions.getActive().onStart {
                        caller.cancel()
                        yield()
                    }
            }

            caller = launch { scheduler(cancelling).sync() }
            caller.join()

            assertTrue(caller.isCancelled)
            assertEquals("Time to train", notifier.showing?.title)
        }

    @Test
    fun `a reminder missed on an earlier day is not shown`() =
        runTest {
            scheduler.sync()
            now = at(MONDAY.plusDays(1), 0, 5)

            scheduler().sync()

            assertNull(notifier.showing)
        }

    @Test
    fun `today's reminder is shown late even when an earlier day's was missed too`() =
        runTest {
            scheduler.sync()
            now = at(MONDAY.plusDays(2), 19, 0)

            scheduler().sync()

            assertEquals("Time to train", notifier.showing?.title)
        }

    @Test
    fun `a reminder set to a time that has passed today is not a missed one`() =
        runTest {
            scheduler.sync()

            preferences.setReminderTime(LocalTime.of(7, 0))
            scheduler.sync()

            assertNull(notifier.showing)
        }

    @Test
    fun `turning the reminder off forgets the one that was missed`() =
        runTest {
            scheduler.sync()
            now = at(MONDAY, 20, 30)

            preferences.setNotificationEnabled(NotificationKind.REMINDERS, enabled = false)
            scheduler.sync()
            preferences.setNotificationEnabled(NotificationKind.REMINDERS, enabled = true)
            scheduler.sync()

            assertNull(notifier.showing)
        }

    @Test
    fun `exactness is read from the system rather than assumed`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(scheduler.isExact())

        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertTrue(scheduler.isExact())
    }

    @Test
    fun `a device that refuses exact alarms still gets its reminders`() =
        runTest {
            ShadowAlarmManager.setCanScheduleExactAlarms(false)

            scheduler.sync()

            assertEquals(3, scheduledAlarms().size)
        }

    /** Everything pending, which for this class is everything this scheduler set. */
    private fun scheduledAlarms() = shadowOf(alarms).scheduledAlarms

    private companion object {
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")

        /** An ordinary Monday, clear of either daylight-saving boundary. */
        val MONDAY: LocalDate = LocalDate.of(2026, 4, 27)

        val MONDAY_MORNING: Long = at(MONDAY, 9, 0)

        val ON_MWF_AT_SIX = UserPreferences(
            notifications = NotificationPreferences(enabled = setOf(NotificationKind.REMINDERS)),
            reminders = ReminderPreferences(),
        )

        fun at(
            date: LocalDate,
            hour: Int,
            minute: Int,
        ): Long = LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(PARIS).toInstant().toEpochMilli()
    }
}
