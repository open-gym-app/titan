package com.titan.core.data.notification

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import androidx.test.core.app.ApplicationProvider
import com.titan.core.data.importer.HistoryImportNotifications
import com.titan.core.domain.notification.NotificationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** That every kind has a channel, at the importance the user was promised. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationChannelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager: NotificationManager = context.getSystemService(NotificationManager::class.java)

    @Test
    fun `every kind gets a channel`() {
        channels().register()

        assertEquals(
            NotificationKind.entries.map { it.channelId }.toSet() + HistoryImportNotifications.CHANNEL_ID,
            manager.notificationChannels.map { it.id }.toSet(),
        )
    }

    @Test
    fun `each channel carries the importance its kind was given`() {
        channels().register()

        val importances = manager.notificationChannels.associate { it.id to it.importance }

        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, importances["reminders"])
        assertEquals(NotificationManager.IMPORTANCE_HIGH, importances["rest_timer"])
        assertEquals(NotificationManager.IMPORTANCE_LOW, importances["session"])
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, importances["progression"])
        assertEquals(NotificationManager.IMPORTANCE_LOW, importances["history_import"])
    }

    @Test
    fun `only the rest timer makes a noise`() {
        channels().register()

        val restTimer = manager.getNotificationChannel("rest_timer")
        assertTrue("the rest timer must vibrate", restTimer.shouldVibrate())
        assertNotNull("the rest timer must have a sound", restTimer.sound)

        val session = manager.getNotificationChannel("session")
        assertFalse(session.shouldVibrate())
        assertNull(session.sound)

        val historyImport = manager.getNotificationChannel("history_import")
        assertFalse(historyImport.shouldVibrate())
        assertNull(historyImport.sound)
    }

    @Test
    fun `the rest timer's sound is a notification rather than an alarm`() {
        channels().register()

        assertEquals(
            AudioAttributes.USAGE_NOTIFICATION,
            manager.getNotificationChannel("rest_timer").audioAttributes?.usage,
        )
    }

    @Test
    fun `every channel says what it is, in words a user could act on`() {
        channels().register()

        manager.notificationChannels.forEach { channel ->
            assertTrue("${channel.id} needs a name", channel.name.isNotBlank())
            assertTrue("${channel.id} needs a description", !channel.description.isNullOrBlank())
        }
    }

    @Test
    fun `registering again changes nothing the user has set`() {
        val channels = channels()
        channels.register()

        manager.getNotificationChannel("rest_timer").let { existing ->
            existing.importance = NotificationManager.IMPORTANCE_LOW
            manager.createNotificationChannel(existing)
        }

        channels.register()

        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            manager.getNotificationChannel("rest_timer").importance,
        )
        assertEquals(NotificationKind.entries.size + 1, manager.notificationChannels.size)
    }

    private fun channels() = NotificationChannels(context, HistoryImportNotifications(context))
}
