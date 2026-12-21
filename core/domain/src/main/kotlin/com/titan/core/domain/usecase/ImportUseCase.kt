package com.titan.core.domain.usecase

import com.titan.core.domain.backup.BackupConstraintException
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.BackupValidator
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.backup.model.ImportProgress
import com.titan.core.domain.backup.model.PreferencesPayload
import com.titan.core.domain.backup.toPreferences
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.timer.BackgroundRestTimer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Restores a device from an export document: parse, validate, wipe, insert, then settings.
 *
 * @property backupRepository the transaction: the wipe and every insert.
 * @property userPreferencesRepository the settings, restored last.
 * @property inProgressSessionRepository the workout draft, cleared before the wipe.
 * @property templateDraftRepository the template draft, cleared with it.
 * @property sessionStateRepository the live session state, set to [SessionState.Idle] first.
 * @property backgroundRestTimer the rest's note and alarm, taken down with the session state.
 * @property idleSessionMonitor the idle nudge's note and alarm, taken down with it.
 * @property reminderScheduler the reminder alarms, re-synced once the settings are written.
 * @property backupLock held from the first write to the last, against exports and delete-all.
 * @property sessionLock held across the session reset and the replace, against transitions.
 * @property rollDrops what rolls the titan drops of the restored levels and achievements not yet rolled, last.
 * @property settleEvolution what decides, from the restored history, the evolution of the grown pets of a file from
 *   before it was stored, after the unlocks.
 */
class ImportUseCase(
    private val backupRepository: BackupRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val inProgressSessionRepository: InProgressSessionRepository,
    private val templateDraftRepository: TemplateDraftRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val backgroundRestTimer: BackgroundRestTimer,
    private val idleSessionMonitor: IdleSessionMonitor,
    private val reminderScheduler: ReminderScheduler,
    private val backupLock: BackupLock = BackupLock.SHARED,
    private val sessionLock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
    private val rollDrops: RollDropsUseCase? = null,
    private val settleEvolution: SettlePetEvolutionUseCase? = null,
) {

    /** Restores the device from [document], an export file this will open and read itself. */
    operator fun invoke(document: ImportSource): Flow<ImportProgress> =
        channelFlow {
            send(ImportProgress.Validating)
            send(restore(document))
        }

    /** Reads, validates and applies [source], answering with the run's terminal progress. */
    private suspend fun ProducerScope<ImportProgress>.restore(source: ImportSource): ImportProgress {
        val parsed = when (val decoded = ExportFormat.decode(source)) {
            is ExportFormat.Decoded.Refused -> return ImportProgress.Failed(decoded.error)
            is ExportFormat.Decoded.Success -> decoded.document
        }
        val violation = BackupValidator.validate(parsed)
        if (violation != null) return ImportProgress.Failed(violation)
        return backupLock.exclusively {
            replace(parsed) ?: withContext(NonCancellable) { applySettings(parsed) }
        }
    }

    /**
     * Clears the device's live state and replaces every table, answering with the failure that stopped it or null once
     * the transaction has committed.
     */
    private suspend fun ProducerScope<ImportProgress>.replace(document: ExportDocument): ImportProgress? =
        sessionLock.withTransition {
            withContext(NonCancellable) { forgetLiveState() ?: replaceRows(document) }
        }

    /** Ends the live session and discards both drafts, answering with the failure that stopped it or null. */
    private suspend fun forgetLiveState(): ImportProgress? =
        try {
            sessionStateRepository.update(SessionState.Idle)
            backgroundRestTimer.set(null)
            idleSessionMonitor.disarm()
            inProgressSessionRepository.clear()
            templateDraftRepository.clear()
            null
        } catch (failure: IOException) {
            ImportProgress.Failed(ImportError.LiveStateNotCleared(failure.message.orEmpty()))
        }

    /**
     * Wipes and refills every table in one transaction, answering with the failure that rolled it back or null once it
     * has committed.
     */
    private suspend fun ProducerScope<ImportProgress>.replaceRows(document: ExportDocument): ImportProgress? {
        val rowsTotal = document.rowCount
        return try {
            backupRepository.replaceAll(document) { table, rowsWritten ->
                send(ImportProgress.Writing(table = table, rowsWritten = rowsWritten, rowsTotal = rowsTotal))
            }
            null
        } catch (failure: BackupConstraintException) {
            ImportProgress.Failed(
                ImportError.ConstraintViolation(failure.message.orEmpty(), liveStateCleared = true),
            )
        } catch (failure: IOException) {
            ImportProgress.Failed(ImportError.IoFailure(failure.message.orEmpty(), liveStateCleared = true))
        }
    }

    /**
     * Writes the document's settings over the device's, re-syncs the reminder alarms and rolls the restored training's
     * titan drops, once the rows are committed.
     */
    private suspend fun applySettings(document: ExportDocument): ImportProgress {
        val settingsFailure = attempt { restorePreferences(document.preferences) }
        val alarmsFailure = attempt { reminderScheduler.sync() }
        attempt { rollDrops?.invoke() }
        attempt { settleEvolution?.invoke() }
        val rows = document.rowCount
        return when {
            settingsFailure != null -> ImportProgress.Failed(
                ImportError.SettingsNotRestored(rowsRestored = rows, reason = settingsFailure.message.orEmpty()),
            )

            alarmsFailure != null -> ImportProgress.Failed(
                ImportError.RemindersNotRescheduled(rowsRestored = rows, reason = alarmsFailure.message.orEmpty()),
            )

            else -> ImportProgress.Complete(rowsWritten = rows)
        }
    }

    /** What [block] threw, or null. */
    private suspend fun attempt(block: suspend () -> Unit): Throwable? =
        runCatching { block() }.exceptionOrNull()?.also { if (it is CancellationException) throw it }

    /** Puts every setting back, having first reset them all. */
    private suspend fun restorePreferences(payload: PreferencesPayload) {
        val preferences = payload.toPreferences()
        userPreferencesRepository.clear()
        userPreferencesRepository.setUnitSystem(preferences.unitSystem)
        userPreferencesRepository.setTheme(preferences.theme)
        userPreferencesRepository.setDefaultRestDuration(preferences.defaultRestDuration)
        userPreferencesRepository.setBarWeight(preferences.barWeight)
        userPreferencesRepository.setPlateInventory(preferences.plateInventory)
        userPreferencesRepository.setTrainingGoal(preferences.trainingGoal)
        userPreferencesRepository.setFitnessLevel(preferences.fitnessLevel)
        userPreferencesRepository.setCustomRepRange(preferences.customRepRange)
        userPreferencesRepository.setCustomIncrement(preferences.customIncrement)
        userPreferencesRepository.setOneRepMaxFormula(preferences.oneRepMaxFormula)
        userPreferencesRepository.setWarmupSuggestions(preferences.warmupSuggestions)
        userPreferencesRepository.setAutoOpenRestTimer(preferences.autoOpenRestTimer)
        userPreferencesRepository.setWeeklyWorkoutGoal(preferences.weeklyWorkoutGoal)
        userPreferencesRepository.setOnboardingCompleted(preferences.onboardingCompleted)
    }
}
