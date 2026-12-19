package com.titan.core.domain.notification

import com.titan.core.domain.model.SessionRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a caller gets by leaving the optional half of a notification alone, and what makes two of them the same
 * notification.
 */
class AppNotificationTest {

    @Test
    fun `a notification is one at a time, and dismissible, unless it says otherwise`() {
        val notification = AppNotification(
            kind = NotificationKind.REST_TIMER,
            title = "Rest over",
            body = "Bench press, set 2 of 5",
        )

        assertEquals(NotificationKind.REST_TIMER, notification.kind)
        assertEquals("Rest over", notification.title)
        assertEquals("Bench press, set 2 of 5", notification.body)
        assertNull(notification.tag)
        assertFalse(notification.ongoing)
        assertFalse(notification.silent)
        assertNull(notification.deepLink)
        assertNull(notification.countdownTo)
        assertEquals(emptyList<NotificationAction>(), notification.actions)
    }

    @Test
    fun `an ongoing notification has to ask to be one`() {
        val session = AppNotification(
            kind = NotificationKind.SESSION,
            title = "Session running",
            body = "Started 40 minutes ago",
            ongoing = true,
        )

        assertTrue(session.ongoing)
    }

    @Test
    fun `a tag is what keeps two notifications of one kind apart`() {
        val monday = AppNotification(
            kind = NotificationKind.REMINDERS,
            title = "Push day",
            body = "Today",
            tag = "monday",
        )
        val thursday = monday.copy(tag = "thursday")

        assertNotEquals(monday, thursday)
        assertNotEquals(monday.toString(), thursday.toString())
    }

    @Test
    fun `two notifications with the same words are the same notification`() {
        val first = AppNotification(NotificationKind.PROGRESSION, "Level 12", "Squat is still climbing")
        val second = AppNotification(NotificationKind.PROGRESSION, "Level 12", "Squat is still climbing")

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
    }

    @Test
    fun `a button carries a target rather than a callback`() {
        val skip = NotificationAction(
            label = "Skip rest",
            target = NotificationTarget.Command(NotificationCommand.SkipRest(SessionRef(7, createdAt = 100))),
        )

        assertEquals("Skip rest", skip.label)
        assertEquals(
            NotificationTarget.Command(NotificationCommand.SkipRest(SessionRef(7, createdAt = 100))),
            skip.target,
        )
    }

    @Test
    fun `a button that opens a screen and one that does not are different targets`() {
        val open = NotificationTarget.Screen(deepLink = "titan://session/7")
        val finish = NotificationTarget.Command(NotificationCommand.FinishSession(SessionRef(7, createdAt = 100)))

        assertEquals("titan://session/7", open.deepLink)
        assertEquals(NotificationCommand.FinishSession(SessionRef(7, createdAt = 100)), finish.command)
        assertNotEquals(NotificationAction("Finish", open), NotificationAction("Finish", finish))
    }

    @Test
    fun `every command names the session it acts on`() {
        assertNotEquals(NotificationCommand.SkipRest(SessionRef(7)), NotificationCommand.SkipRest(SessionRef(8)))
        assertEquals(7L, NotificationCommand.SkipRest(SessionRef(7, createdAt = 100)).session.sessionId)
        assertEquals(7L, NotificationCommand.FinishSession(SessionRef(7, createdAt = 100)).session.sessionId)
        assertEquals(7L, NotificationCommand.DiscardSession(SessionRef(7, createdAt = 100)).session.sessionId)
        assertNotEquals(
            NotificationCommand.FinishSession(SessionRef(7, createdAt = 100)),
            NotificationCommand.FinishSession(SessionRef(7, createdAt = 200)),
        )
        assertNotEquals(
            NotificationCommand.SkipRest(SessionRef(7, createdAt = 100)),
            NotificationCommand.SkipRest(SessionRef(7, createdAt = 200)),
        )
    }

    @Test
    fun `a countdown notification is posted once and ticked by the platform`() {
        val rest = AppNotification(
            kind = NotificationKind.REST_TIMER,
            title = "Resting",
            body = "Bench press, set 3 next",
            ongoing = true,
            silent = true,
            deepLink = "titan://session/7",
            countdownTo = 1_700_000_090_000,
            actions = listOf(SKIP_REST),
        )

        assertTrue(rest.silent)
        assertEquals(1_700_000_090_000, rest.countdownTo)
        assertEquals("titan://session/7", rest.deepLink)
        assertEquals(listOf(SKIP_REST), rest.actions)
    }

    private companion object {
        val SKIP_REST = NotificationAction(
            label = "Skip rest",
            target = NotificationTarget.Command(NotificationCommand.SkipRest(SessionRef(7))),
        )
    }
}
