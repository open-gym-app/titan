package com.titan.core.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * A [BroadcastReceiver] whose work is a suspend function, kept alive with [goAsync] while it runs. Runs on the main
 * thread, which the process lifecycle requires.
 */
abstract class SuspendingBroadcastReceiver : BroadcastReceiver() {

    protected abstract suspend fun handle(
        context: Context,
        intent: Intent,
    )

    final override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                handle(context, intent)
            } finally {
                pending.finish()
            }
        }
    }
}
