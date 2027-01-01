package com.titan.core.data.repository

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.titan.core.data.backup.AutoBackupFiles
import com.titan.core.data.db.DatabaseSeed
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.withRollupDeferred
import com.titan.core.data.di.DATABASE_NAME
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.file.AtomicDocument
import com.titan.core.data.photo.ProgressPhotoFiles
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.repository.PendingRewardsRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.usecase.SessionLifecycleLock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The device's whole local state, counted and erased as one. [deleteAll] goes in this order: session state, rest and
 * idle alarms, drafts, rows, backups and photos, then settings and reminder alarms. It holds [BackupLock] and
 * [SessionLifecycleLock] throughout. The catalogue and the default templates are seeded again. Failures propagate; the
 * weekly backup's schedule is kept. A file under `no_backup/` marks a wipe under way, for [finishInterruptedDelete].
 */
@Singleton
class LocalDataRepositoryImpl @Inject constructor(
    private val database: TitanDatabase,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val inProgressSessionRepository: InProgressSessionRepository,
    private val pendingRewardsRepository: PendingRewardsRepository,
    private val templateDraftRepository: TemplateDraftRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val backgroundRestTimer: BackgroundRestTimer,
    private val idleSessionMonitor: IdleSessionMonitor,
    private val reminderScheduler: ReminderScheduler,
    private val backupFiles: AutoBackupFiles,
    private val autoBackupRepository: AutoBackupRepository,
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LocalDataRepository {

    private val localDataDao get() = database.localDataDao()

    /* The process-wide instances. */
    private val backupLock = BackupLock.SHARED
    private val sessionLock = SessionLifecycleLock.SHARED

    /** Present while a wipe runs, so only a process that died during one leaves it. */
    private val wipeUnderWay = AtomicDocument(context.noBackupFilesDir, WIPE_UNDER_WAY, ioDispatcher)

    /** The counts. Never fails: a storage failure emits zeroes once, then retries. */
    override fun observeFootprint(): Flow<DataFootprint> =
        combine(
            combine(
                localDataDao.countSessions(),
                localDataDao.countSets(),
                localDataDao.countTemplates(),
                localDataDao.countPersonalRecords(),
                localDataDao.countCustomExercises(),
                localDataDao.countBodyMeasurements(),
                localDataDao.countProgressPhotos(),
            ) { it },
            localDataDao.firstSessionAt(),
        ) { counts, firstSessionAt ->
            DataFootprint(
                sessions = counts[SESSIONS],
                sets = counts[SETS],
                templates = counts[TEMPLATES],
                personalRecords = counts[PERSONAL_RECORDS],
                customExercises = counts[CUSTOM_EXERCISES],
                bodyMeasurements = counts[BODY_MEASUREMENTS],
                progressPhotos = counts[PROGRESS_PHOTOS],
                firstSessionAt = firstSessionAt,
                databaseBytes = databaseBytes(),
            )
        }
            .retryWhen { cause, attempt ->
                if (cause !is SQLiteException && cause !is IOException) return@retryWhen false
                if (attempt == 0L) emit(DataFootprint())
                delay(RETRY_DELAY)
                true
            }
            .distinctUntilChanged()
            .conflate()
            .flowOn(ioDispatcher)

    /** Waiting for the locks can be cancelled; the wipe itself can't. */
    override suspend fun deleteAll() = lockedForWipe { markedWipe() }

    /** Waits for a wipe running in this process, and does not repeat it. */
    override suspend fun finishInterruptedDelete() {
        if (!wipeUnderWay.exists()) return
        lockedForWipe { if (wipeUnderWay.exists()) markedWipe() }
    }

    private suspend fun lockedForWipe(block: suspend () -> Unit) {
        backupLock.exclusively {
            sessionLock.withTransition {
                withContext(ioDispatcher + NonCancellable) { block() }
            }
        }
    }

    /** [wipe], marked as under way until it succeeds or fails. */
    private suspend fun markedWipe() {
        runCatching { wipeUnderWay.write { "" } }
        try {
            wipe()
        } finally {
            wipeUnderWay.delete()
        }
    }

    /** The wipe itself. Also resets the `AUTOINCREMENT` counters. */
    private suspend fun wipe() {
        sessionStateRepository.update(SessionState.Idle)
        backgroundRestTimer.set(null)
        idleSessionMonitor.disarm()
        inProgressSessionRepository.clear()
        pendingRewardsRepository.clear()
        templateDraftRepository.clear()
        database.withRollupDeferred { localDataDao.deleteHistory() }
        database.clearAllTables()
        database.withTransaction {
            val writable = database.openHelper.writableDatabase
            // Runs before the seed, whose explicit ids set the counters again.
            writable.execSQL(RESET_ID_COUNTERS)
            DatabaseSeed.insertInto(writable, context)
        }
        val stuckBackups = deleteBackups() + deleteProgressPhotos()
        autoBackupRepository.forgetRuns()
        userPreferencesRepository.clear()
        reminderScheduler.sync()
        if (stuckBackups.isNotEmpty()) {
            throw IOException("could not delete ${stuckBackups.joinToString { it.path }}")
        }
    }

    /** Empties `backups/` under both roots and returns the files it could not delete. Two passes. */
    private fun deleteBackups(): List<File> {
        val directories = backupFiles.everyDirectoryToWipe
        var stuck = emptyList<File>()
        repeat(BACKUP_DELETE_PASSES) {
            stuck = directories
                .flatMap { it.listFiles().orEmpty().asList() }
                .filter { !it.deleteRecursively() && it.exists() }
        }
        return stuck
    }

    /** Empties the private photo directory and returns the files it could not delete. */
    private fun deleteProgressPhotos(): List<File> =
        ProgressPhotoFiles.directory(context).listFiles().orEmpty().filter { !it.delete() && it.exists() }

    /** The size of the database and its WAL files in bytes, or 0 if it can't be measured. */
    private fun databaseBytes(): Long {
        val main = context.getDatabasePath(DATABASE_NAME)
        return runCatching {
            listOf(main, File(main.path + WAL_SUFFIX), File(main.path + SHM_SUFFIX))
                .filter { it.exists() }
                .sumOf { it.length() }
        }.getOrDefault(0)
    }

    /* Positions in `combine`'s array of counts. */
    internal companion object {

        const val WIPE_UNDER_WAY = "wipe-under-way"

        const val WAL_SUFFIX = "-wal"
        const val SHM_SUFFIX = "-shm"

        /** Forgets the largest id every `AUTOINCREMENT` table has held. */
        const val RESET_ID_COUNTERS = "DELETE FROM sqlite_sequence"

        const val BACKUP_DELETE_PASSES = 2

        val RETRY_DELAY: Duration = 1.seconds

        const val SESSIONS = 0
        const val SETS = 1
        const val TEMPLATES = 2
        const val PERSONAL_RECORDS = 3
        const val CUSTOM_EXERCISES = 4
        const val BODY_MEASUREMENTS = 5
        const val PROGRESS_PHOTOS = 6
    }
}
