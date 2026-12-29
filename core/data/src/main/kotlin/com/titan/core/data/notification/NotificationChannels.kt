package com.titan.core.data.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.titan.core.data.R
import com.titan.core.data.importer.HistoryImportNotifications
import com.titan.core.domain.notification.NotificationKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The app's notification channels, one per kind, registered at every start. The ids are persisted. */
@Singleton
class NotificationChannels @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val historyImport: HistoryImportNotifications,
) {

    fun register() {
        NotificationManagerCompat.from(context)
            .createNotificationChannelsCompat(NotificationKind.entries.map(::channelFor) + historyImport.channel())
    }

    private fun channelFor(kind: NotificationKind): NotificationChannelCompat =
        NotificationChannelCompat.Builder(kind.channelId, kind.importance)
            .setName(context.getString(kind.nameRes))
            .setDescription(context.getString(kind.descriptionRes))
            .setVibrationEnabled(kind == NotificationKind.REST_TIMER)
            .apply {
                when (kind) {
                    NotificationKind.REST_TIMER -> setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )

                    NotificationKind.SESSION -> setSound(null, null)

                    NotificationKind.REMINDERS, NotificationKind.PROGRESSION -> Unit
                }
            }
            .build()
}

/** Persisted by the system. */
internal val NotificationKind.channelId: String
    get() = when (this) {
        NotificationKind.REMINDERS -> "reminders"
        NotificationKind.REST_TIMER -> "rest_timer"
        NotificationKind.SESSION -> "session"
        NotificationKind.PROGRESSION -> "progression"
    }

internal val NotificationKind.importance: Int
    get() = when (this) {
        NotificationKind.REMINDERS -> NotificationManagerCompat.IMPORTANCE_DEFAULT
        NotificationKind.REST_TIMER -> NotificationManagerCompat.IMPORTANCE_HIGH
        NotificationKind.SESSION -> NotificationManagerCompat.IMPORTANCE_LOW
        NotificationKind.PROGRESSION -> NotificationManagerCompat.IMPORTANCE_DEFAULT
    }

internal val NotificationKind.nameRes: Int
    get() = when (this) {
        NotificationKind.REMINDERS -> R.string.notification_channel_reminders
        NotificationKind.REST_TIMER -> R.string.notification_channel_rest_timer
        NotificationKind.SESSION -> R.string.notification_channel_session
        NotificationKind.PROGRESSION -> R.string.notification_channel_progression
    }

internal val NotificationKind.descriptionRes: Int
    get() = when (this) {
        NotificationKind.REMINDERS -> R.string.notification_channel_reminders_description
        NotificationKind.REST_TIMER -> R.string.notification_channel_rest_timer_description
        NotificationKind.SESSION -> R.string.notification_channel_session_description
        NotificationKind.PROGRESSION -> R.string.notification_channel_progression_description
    }
