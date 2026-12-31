package com.titan.core.data.repository

import android.content.Context
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.file.AtomicDocument
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.repository.PendingRewardsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject
import javax.inject.Singleton

/** The session whose rewards are unpaid, as `<id> <created_at>` in a file under `no_backup/`. */
@Singleton
class PendingRewardsRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : PendingRewardsRepository {

    private val document = AtomicDocument(context.noBackupFilesDir, DOCUMENT_NAME, ioDispatcher)

    override suspend fun save(session: SessionRef) = document.write { "${session.sessionId} ${session.createdAt}" }

    override suspend fun load(): SessionRef? {
        val fields = document.read()?.split(' ')?.map { it.toLongOrNull() ?: return null } ?: return null
        return if (fields.size == 2) SessionRef(sessionId = fields[0], createdAt = fields[1]) else null
    }

    override suspend fun clear() = document.delete()

    companion object {
        const val DOCUMENT_NAME = "pending-rewards"
    }
}
