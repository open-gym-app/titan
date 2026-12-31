package com.titan.feature.settings.backup

import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.WorkoutSessionRow
import com.titan.core.domain.backup.toPayload
import com.titan.core.domain.fake.FakeAutoBackupRepository
import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.FakeTemplateDraftRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.RecordingAutoBackupScheduler
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.fake.oversizedDocument
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.LocalDataRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Everything `BackupViewModel` is constructed from, in memory. */
class BackupTestBackend {

    private val stored = MutableStateFlow(EMPTY_DOCUMENT)

    val preferences = FakeUserPreferencesRepository()
    val draft = FakeInProgressSessionRepository()
    val templateDraft = FakeTemplateDraftRepository()
    val sessionState = FakeSessionStateRepository()
    val autoBackup = FakeAutoBackupRepository()
    val scheduler = RecordingAutoBackupScheduler()
    val reminders = RecordingReminderScheduler()

    /** The document currently "in the database". */
    val document: ExportDocument get() = stored.value

    val backupRepository: BackupRepository = object : BackupRepository {

        override suspend fun rowCounts(): Map<BackupTable, Long> =
            BackupTable.entries.associateWith { stored.value.rows(it).size.toLong() }

        override suspend fun readPage(
            table: BackupTable,
            offset: Int,
            after: BackupRow?,
            limit: Int,
        ): List<BackupRow> = stored.value.rows(table).drop(offset).take(limit)

        override suspend fun <T> readConsistently(block: suspend () -> T): T = block()

        override suspend fun replaceAll(
            document: ExportDocument,
            onTableWritten: suspend (BackupTable, Long) -> Unit,
        ) {
            var written = 0L
            for (table in BackupTable.entries) {
                written += document.rows(table).size
                onTableWritten(table, written)
            }
            stored.value = document
        }
    }

    /** The footprint, derived from what is stored. */
    val localDataRepository: LocalDataRepository = object : LocalDataRepository {

        override fun observeFootprint(): Flow<DataFootprint> =
            stored.map { document ->
                DataFootprint(
                    sessions = document.workoutSession.size,
                    sets = document.workoutSet.size,
                    firstSessionAt = document.workoutSession.minOfOrNull { it.createdAt },
                    databaseBytes = document.rowCount * BYTES_PER_ROW,
                )
            }

        override suspend fun finishInterruptedDelete() = Unit

        override suspend fun deleteAll() {
            stored.value = EMPTY_DOCUMENT
        }
    }

    /** Puts one finished session in the store. */
    fun seedOneSession() {
        stored.update { document ->
            document.copy(
                workoutSession = listOf(
                    WorkoutSessionRow(
                        id = 1,
                        name = "Push Day",
                        completedAt = SESSION_CREATED_AT + HOUR_MILLIS,
                        isInProgress = false,
                        lastActiveAt = SESSION_CREATED_AT + HOUR_MILLIS,
                        createdAt = SESSION_CREATED_AT,
                        updatedAt = SESSION_CREATED_AT + HOUR_MILLIS,
                    ),
                ),
            )
        }
    }

    /** Puts more in the store than a restore reads. */
    fun seedTooMuchToRestore() {
        stored.value = oversizedDocument()
    }

    /** Empties the store, standing in for the device an exported file is restored onto. */
    fun wipe() {
        stored.value = EMPTY_DOCUMENT
    }

    fun sessionCount(): Int = stored.value.workoutSession.size

    companion object {

        /** 2024-04-01. */
        const val SESSION_CREATED_AT = 1_711_929_600_000L

        private const val HOUR_MILLIS = 3_600_000L

        /** An invented figure. */
        private const val BYTES_PER_ROW = 256L

        private val EMPTY_DOCUMENT = ExportDocument(
            exportedAt = 0,
            appVersion = "",
            preferences = UserPreferences().toPayload(),
        )
    }
}
