package com.titan.core.data.notification

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Whether the user is looking at this app. Asked of the process. */
interface AppForegroundState {

    /** True while at least one of this app's activities is started. */
    suspend fun isInForeground(): Boolean
}

@Singleton
class ProcessForegroundState @Inject constructor() : AppForegroundState {

    /** [ProcessLifecycleOwner]'s registry is main-thread only. */
    override suspend fun isInForeground(): Boolean =
        withContext(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
}
