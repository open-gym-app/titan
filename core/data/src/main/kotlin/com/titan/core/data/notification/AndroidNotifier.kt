package com.titan.core.data.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.titan.core.data.R
import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationAction
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationOutcome
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.NotificationTarget
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.repository.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts through `NotificationManagerCompat`, if the user's preference and the system permission both allow it. One id
 * per kind. The lock screen shows only the title and a countdown. Never requests the permission.
 */
@Singleton
class AndroidNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val permission: NotificationPermission,
) : Notifier {

    override suspend fun post(notification: AppNotification): NotificationOutcome {
        val preferences = userPreferencesRepository.observe().first().notifications
        if (notification.kind !in preferences) return NotificationOutcome.SUPPRESSED_BY_PREFERENCE
        if (!permission.areNotificationsAllowed()) return NotificationOutcome.SUPPRESSED_BY_PERMISSION

        return try {
            NotificationManagerCompat.from(context)
                .notify(notification.tag, notification.kind.notificationId, build(notification))
            NotificationOutcome.POSTED
        } catch (_: SecurityException) {
            NotificationOutcome.SUPPRESSED_BY_PERMISSION
        }
    }

    override suspend fun cancel(
        kind: NotificationKind,
        tag: String?,
    ) {
        NotificationManagerCompat.from(context).cancel(tag, kind.notificationId)
    }

    private fun build(notification: AppNotification): Notification =
        NotificationCompat.Builder(context, notification.kind.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.title)
            .setContentText(notification.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
            .setCategory(notification.kind.category)
            .setOngoing(notification.ongoing)
            .setSilent(notification.silent)
            .apply {
                notification.deepLink?.let { setContentIntent(context.open(it)) }
                notification.countdownTo?.let { countdownTo(it) }
                notification.actions.forEach { addAction(NO_ACTION_ICON, it.label, context.press(it)) }
            }
            .setAutoCancel(!notification.ongoing)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(redacted(notification))
            .build()

    /** [notification] for a lock screen that hides sensitive content: the title and the countdown. */
    private fun redacted(notification: AppNotification): Notification =
        NotificationCompat.Builder(context, notification.kind.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.title)
            .setCategory(notification.kind.category)
            .apply { notification.countdownTo?.let { countdownTo(it) } }
            .build()

    /** A countdown to [deadline], ticked by the system. */
    private fun NotificationCompat.Builder.countdownTo(deadline: Long): NotificationCompat.Builder =
        setWhen(deadline)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
}

/** A tap on the notification, as an `ACTION_VIEW` of the deep link within this package. */
private fun Context.open(deepLink: String): PendingIntent =
    PendingIntent.getActivity(
        this,
        DEEP_LINK_REQUEST_CODE,
        Intent(Intent.ACTION_VIEW, deepLink.toUri()).setPackage(packageName),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

/** A press on a notification's button: an activity if it opens the app, a broadcast otherwise. */
private fun Context.press(action: NotificationAction): PendingIntent =
    when (val target = action.target) {
        is NotificationTarget.Screen -> open(target.deepLink)

        is NotificationTarget.Command -> PendingIntent.getBroadcast(
            this,
            NotificationCommands.requestCode(target.command),
            NotificationCommands.intent(this, target.command),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

/** One notification per kind with one link each. */
private const val DEEP_LINK_REQUEST_CODE = 0

private const val NO_ACTION_ICON = 0

/** The kind's fixed notification id. */
internal val NotificationKind.notificationId: Int
    get() = when (this) {
        NotificationKind.REMINDERS -> 1
        NotificationKind.REST_TIMER -> 2
        NotificationKind.SESSION -> 3
        NotificationKind.PROGRESSION -> 4
    }

/** What the system should treat this as when it is deciding what may interrupt. */
internal val NotificationKind.category: String
    get() = when (this) {
        NotificationKind.REMINDERS -> NotificationCompat.CATEGORY_REMINDER
        NotificationKind.REST_TIMER -> NotificationCompat.CATEGORY_ALARM
        NotificationKind.SESSION -> NotificationCompat.CATEGORY_REMINDER
        NotificationKind.PROGRESSION -> NotificationCompat.CATEGORY_STATUS
    }
