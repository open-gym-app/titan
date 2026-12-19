package com.titan.core.domain.notification

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the interface promises. */
class NotifierTest {

    private val notifier = RecordingNotifier()

    @Test
    fun `every refusal comes back as an outcome rather than as an exception`() =
        runTest {
            NotificationOutcome.entries.forEach { outcome ->
                notifier.outcome = outcome

                assertEquals(outcome, notifier.post(REST_OVER))
            }
        }

    @Test
    fun `cancelling without a tag takes back the untagged notification`() =
        runTest {
            notifier.cancel(NotificationKind.SESSION)

            assertEquals(listOf(NotificationKind.SESSION to null), notifier.cancelled)
        }

    @Test
    fun `a tagged notification is taken back by its own tag`() =
        runTest {
            notifier.cancel(NotificationKind.REMINDERS, tag = "monday")

            assertEquals(listOf(NotificationKind.REMINDERS to "monday"), notifier.cancelled)
        }

    /** A [Notifier] that posts nothing and remembers what it was asked to do. */
    private class RecordingNotifier : Notifier {

        var outcome: NotificationOutcome = NotificationOutcome.POSTED

        val cancelled = mutableListOf<Pair<NotificationKind, String?>>()

        override suspend fun post(notification: AppNotification): NotificationOutcome = outcome

        override suspend fun cancel(
            kind: NotificationKind,
            tag: String?,
        ) {
            cancelled += kind to tag
        }
    }

    private companion object {
        val REST_OVER = AppNotification(
            kind = NotificationKind.REST_TIMER,
            title = "Rest over",
            body = "Bench press, set 2 of 5",
        )
    }
}
