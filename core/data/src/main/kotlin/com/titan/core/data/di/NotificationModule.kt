package com.titan.core.data.di

import com.titan.core.data.notification.AndroidBackgroundRestTimer
import com.titan.core.data.notification.AndroidIdleSessionMonitor
import com.titan.core.data.notification.AndroidNotificationPermission
import com.titan.core.data.notification.AndroidNotifier
import com.titan.core.data.notification.AndroidProgressionAnnouncer
import com.titan.core.data.notification.AndroidReminderScheduler
import com.titan.core.data.notification.AppForegroundState
import com.titan.core.data.notification.ProcessForegroundState
import com.titan.core.data.notification.RestSkipRequestsImpl
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.notification.ProgressionAnnouncer
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestSkipRequests
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationModule {

    @Binds
    @Singleton
    abstract fun bindNotifier(impl: AndroidNotifier): Notifier

    @Binds
    @Singleton
    abstract fun bindNotificationPermission(impl: AndroidNotificationPermission): NotificationPermission

    @Binds
    @Singleton
    abstract fun bindBackgroundRestTimer(impl: AndroidBackgroundRestTimer): BackgroundRestTimer

    @Binds
    @Singleton
    abstract fun bindIdleSessionMonitor(impl: AndroidIdleSessionMonitor): IdleSessionMonitor

    @Binds
    @Singleton
    abstract fun bindProgressionAnnouncer(impl: AndroidProgressionAnnouncer): ProgressionAnnouncer

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: AndroidReminderScheduler): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindRestSkipRequests(impl: RestSkipRequestsImpl): RestSkipRequests

    @Binds
    @Singleton
    abstract fun bindAppForegroundState(impl: ProcessForegroundState): AppForegroundState
}
