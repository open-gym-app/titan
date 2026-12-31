package com.titan.core.data.notification

import android.content.Context
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.file.AtomicDocument
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject
import javax.inject.Singleton

/** When the soonest armed reminder is due, in epoch milliseconds, kept in a file under `no_backup/` until it is shown. */
@Singleton
class ArmedReminder @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) {

    private val document = AtomicDocument(context.noBackupFilesDir, DOCUMENT_NAME, ioDispatcher)

    /** Replaces the stored time with [at], or forgets it for null. */
    suspend fun set(at: Long?) = if (at == null) document.delete() else document.write { at.toString() }

    /** The stored time, or null when no reminder is armed or the file can't be read. */
    suspend fun get(): Long? = document.read()?.toLongOrNull()

    companion object {
        const val DOCUMENT_NAME = "armed-reminder"
    }
}
