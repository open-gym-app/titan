package com.titan.core.domain.usecase

import com.titan.core.domain.backup.BackupConstraintException
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.asSource
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.backup.model.ImportProgress
import com.titan.core.domain.backup.model.WorkoutSetRow
import com.titan.core.domain.backup.sampleDocument
import com.titan.core.domain.backup.samplePreferences
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.TemplateDraft
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.repository.FakeInProgressSessionRepository
import com.titan.core.domain.repository.FakeTemplateDraftRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.timer.BackgroundRest
import com.titan.core.domain.timer.BackgroundRestTimer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What an import does, and — for every way it can be refused — what it leaves behind. */
class ImportUseCaseTest {

    private val json = Json {
        encodeDefaults = true
        explicitNulls = true
    }
    private val timeline = mutableListOf<String>()
    private val backup = FakeBackupRepository(emptyDocument()).also { it.timeline = timeline }
    private val preferences = RecordingUserPreferencesRepository(timeline)
    private val draft = FakeInProgressSessionRepository(ActiveSession(sessionId = 7, startedAt = 1_000))
    private val templateDraft = FakeTemplateDraftRepository(TemplateDraft(templateId = 3, name = "Push"))
    private val sessionState = FakeSessionStateRepository(SessionState.Active(sessionId = 7, startedAt = 1_000))
    private val reminders = TimelineReminderScheduler(timeline)
    private val restTimer = CountingRestTimer()
    private val idleMonitor = CountingIdleMonitor()

    /** This class's own locks. */
    private val backupLock = BackupLock()
    private val sessionLock = SessionLifecycleLock()

    @Test
    fun `a valid document is written to the database whole`() =
        runTest {
            val document = sampleDocument()

            val emissions = importer().invoke(encode(document)).toList()

            assertEquals(document, backup.replaced)
            assertEquals(ImportProgress.Complete(rowsWritten = document.rowCount), emissions.last())
        }

    @Test
    fun `validating is the first thing reported`() =
        runTest {
            val emissions = importer().invoke(encode(sampleDocument())).toList()

            assertEquals(ImportProgress.Validating, emissions.first())
        }

    @Test
    fun `every table is named on the way through`() =
        runTest {
            val emissions = importer().invoke(encode(sampleDocument())).toList()

            val named = emissions.filterIsInstance<ImportProgress.Writing>().map { it.table }.toSet()
            assertEquals(BackupTable.entries.toSet(), named)
        }

    @Test
    fun `progress counts up to the document's own row count`() =
        runTest {
            val document = sampleDocument()

            val emissions = importer().invoke(encode(document)).toList()

            val writing = emissions.filterIsInstance<ImportProgress.Writing>()
            assertTrue(writing.all { it.rowsTotal == document.rowCount })
            assertEquals(document.rowCount, writing.last().rowsWritten)
        }

    @Test
    fun `the live session and its draft are forgotten`() =
        runTest {
            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(SessionState.Idle, sessionState.current)
            assertEquals(1, draft.clearCount)
        }

    @Test
    fun `the workout's rest and idle nudge are taken down before the rows are replaced`() =
        runTest {
            var seenAtReplace: Pair<List<BackgroundRest?>, Int>? = null
            backup.onReplaceAll = { seenAtReplace = restTimer.published.toList() to idleMonitor.disarms }

            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(listOf<BackgroundRest?>(null) to 1, seenAtReplace)
        }

    @Test
    fun `the settings are applied after the rows`() =
        runTest {
            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(FakeBackupRepository.REPLACE_ALL, timeline.first())
            assertTrue(
                "the settings should follow the rows: $timeline",
                timeline.drop(1).all { it != FakeBackupRepository.REPLACE_ALL },
            )
        }

    @Test
    fun `the settings are reset before they are written`() =
        runTest {
            importer().invoke(encode(sampleDocument())).toList()

            val writes = timeline.drop(1)
            assertEquals("clear", writes.first())
        }

    @Test
    fun `the settings restored are the document's`() =
        runTest {
            importer().invoke(encode(sampleDocument())).toList()

            val restored = preferences.observe().first()
            assertEquals(UnitSystem.IMPERIAL, restored.unitSystem)
            assertEquals(ThemePreference.DARK, restored.theme)
            assertEquals(120.seconds, restored.defaultRestDuration)
            assertEquals(45_000_000L, restored.barWeight)
            assertEquals(TrainingGoal.HYPERTROPHY, restored.trainingGoal)
            assertEquals(FitnessLevel.ADVANCED, restored.fitnessLevel)
            assertEquals(RepRange(6, 10), restored.customRepRange)
            assertEquals(1_250_000L, restored.customIncrement)
            assertEquals(OneRepMaxFormula.BRZYCKI, restored.oneRepMaxFormula)
            assertFalse(restored.warmupSuggestions)
            assertEquals(3, restored.weeklyWorkoutGoal)
            assertFalse(restored.autoOpenRestTimer)
            assertTrue(restored.onboardingCompleted)
            assertEquals(listOf(20_000_000L, 10_000_000L), restored.plateInventory?.stock?.map { it.weight })
        }

    @Test
    fun `warm-up suggestions switched off in the document stay off`() =
        runTest {
            val document = sampleDocument(preferences = samplePreferences().copy(warmupSuggestions = false))

            importer().invoke(encode(document)).toList()

            assertFalse(preferences.observe().first().warmupSuggestions)
        }

    @Test
    fun `an unchosen rack in the document unchooses the device's`() =
        runTest {
            preferences.setPlateInventory(PlateInventory.METRIC)
            val document = sampleDocument(preferences = samplePreferences().copy(plateInventory = null))

            importer().invoke(encode(document)).toList()

            assertNull(preferences.observe().first().plateInventory)
        }

    @Test
    fun `a document written before the fitness level existed imports as a beginner`() =
        runTest {
            preferences.setFitnessLevel(FitnessLevel.ADVANCED)
            val older = text(sampleDocument()).replace(",\"fitness_level\":\"ADVANCED\"", "")
            check("fitness_level" !in older) { "the key must be absent, not null, for this to be a v1 file" }

            val outcome = importer().invoke(older.asSource()).toList()

            assertTrue(outcome.last() is ImportProgress.Complete)
            assertEquals(FitnessLevel.BEGINNER, preferences.observe().first().fitnessLevel)
        }

    @Test
    fun `a document written before the custom range existed imports with the default range`() =
        runTest {
            preferences.setCustomRepRange(RepRange(5, 5))
            preferences.setCustomIncrement(2_000_000)
            val older = text(sampleDocument())
                .replace(",\"custom_rep_range_min\":6", "")
                .replace(",\"custom_rep_range_max\":10", "")
                .replace(",\"custom_increment_milligrams\":1250000", "")
            check("custom_" !in older) { "the keys must be absent, not null, for this to be a v1 file" }

            val outcome = importer().invoke(older.asSource()).toList()

            assertTrue(outcome.last() is ImportProgress.Complete)
            val restored = preferences.observe().first()
            assertEquals(RepRange.DEFAULT_CUSTOM, restored.customRepRange)
            assertNull(restored.customIncrement)
        }

    @Test
    fun `a document from a newer version is refused, and nothing is touched`() =
        runTest {
            val newer = text(sampleDocument()).replace(
                "\"schema_version\":${ExportDocument.SCHEMA_VERSION}",
                "\"schema_version\":${ExportDocument.SCHEMA_VERSION + 1}",
            )

            val emissions = importer().invoke(newer.asSource()).toList()

            assertEquals(
                ImportProgress.Failed(
                    ImportError.UnsupportedSchemaVersion(
                        found = ExportDocument.SCHEMA_VERSION + 1,
                        supported = ExportDocument.SCHEMA_VERSION,
                    ),
                ),
                emissions.last(),
            )
            assertUntouched()
        }

    @Test
    fun `a document that is not JSON is refused, and nothing is touched`() =
        runTest {
            val emissions = importer().invoke("this is not a backup".asSource()).toList()

            assertTrue(failure(emissions) is ImportError.MalformedJson)
            assertUntouched()
        }

    @Test
    fun `a dangling foreign key is refused, and nothing is touched`() =
        runTest {
            val document = sampleDocument().let {
                it.copy(
                    workoutSet = it.workoutSet + WorkoutSetRow(
                        id = 99,
                        sessionExerciseId = 999,
                        setNumber = 1,
                        completedAt = 0,
                        createdAt = 0,
                        updatedAt = 0,
                    ),
                )
            }

            val emissions = importer().invoke(encode(document)).toList()

            val error = failure(emissions)
            assertTrue(error is ImportError.ConstraintViolation)
            assertTrue(
                (error as ImportError.ConstraintViolation).reason.contains("workout_set.session_exercise_id 999"),
            )
            assertUntouched()
        }

    @Test
    fun `a constraint the database refuses is reported as a constraint violation`() =
        runTest {
            backup.replaceFailure = BackupConstraintException("UNIQUE constraint failed: tag.name")

            val emissions = importer().invoke(encode(sampleDocument())).toList()

            assertEquals(
                ImportProgress.Failed(
                    ImportError.ConstraintViolation("UNIQUE constraint failed: tag.name", liveStateCleared = true),
                ),
                emissions.last(),
            )
        }

    @Test
    fun `a device that cannot take the rows is an IO failure that cleared the live state`() =
        runTest {
            backup.replaceFailure = IOException("database or disk is full")

            val emissions = importer().invoke(encode(sampleDocument())).toList()

            assertEquals(
                ImportProgress.Failed(ImportError.IoFailure("database or disk is full", liveStateCleared = true)),
                emissions.last(),
            )
        }

    @Test
    fun `a settings write that cannot land is reported as settings not restored`() =
        runTest {
            preferences.failure = IOException("read-only filesystem")
            val document = sampleDocument()

            val emissions = importer().invoke(encode(document)).toList()

            assertEquals(
                ImportProgress.Failed(
                    ImportError.SettingsNotRestored(rowsRestored = document.rowCount, reason = "read-only filesystem"),
                ),
                emissions.last(),
            )
            assertEquals(document, backup.replaced)
        }

    @Test
    fun `any failure writing the settings after the commit is settings not restored`() =
        runTest {
            preferences.failure = IllegalStateException("the store's own bug")

            val emissions = importer().invoke(encode(sampleDocument())).toList()

            assertTrue(
                "expected SettingsNotRestored, was ${emissions.last()}",
                (emissions.last() as ImportProgress.Failed).error is ImportError.SettingsNotRestored,
            )
        }

    @Test
    fun `the reminder alarms are re-synced after the settings`() =
        runTest {
            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(1, reminders.syncs)
            assertEquals("the sync should follow every settings write: $timeline", SYNC, timeline.last())
        }

    @Test
    fun `the reminder alarms are re-synced even when a setting cannot be written`() =
        runTest {
            preferences.failure = IOException("read-only filesystem")

            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(1, reminders.syncs)
        }

    @Test
    fun `an alarm sync that fails on its own is reported as reminders not rescheduled`() =
        runTest {
            reminders.failure = IllegalStateException("alarm manager unavailable")
            val document = sampleDocument()

            val emissions = importer().invoke(encode(document)).toList()

            assertEquals(
                ImportProgress.Failed(
                    ImportError.RemindersNotRescheduled(
                        rowsRestored = document.rowCount,
                        reason = "alarm manager unavailable",
                    ),
                ),
                emissions.last(),
            )
            assertEquals(document, backup.replaced)
        }

    @Test
    fun `a settings failure is reported over an alarm sync failure`() =
        runTest {
            preferences.failure = IOException("read-only filesystem")
            reminders.failure = IllegalStateException("alarm manager unavailable")

            val emissions = importer().invoke(encode(sampleDocument())).toList()

            assertTrue(
                "expected SettingsNotRestored, was ${emissions.last()}",
                failure(emissions) is ImportError.SettingsNotRestored,
            )
        }

    @Test
    fun `a refused document re-syncs nothing`() =
        runTest {
            importer().invoke(encode(sampleDocument().copy(schemaVersion = 99))).toList()

            assertEquals(0, reminders.syncs)
        }

    @Test
    fun `the live state is cleared before the transaction and stays cleared if it rolls back`() =
        runTest {
            var seenAtReplace: Triple<SessionState, Int, Int>? = null
            backup.onReplaceAll = {
                val state = sessionState.current
                seenAtReplace = Triple(state, draft.clearCount, templateDraft.clearCount)
            }
            backup.replaceFailure = BackupConstraintException("UNIQUE constraint failed: tag.name")

            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(Triple(SessionState.Idle, 1, 1), seenAtReplace)
            assertNull("the rows should have rolled back", backup.replaced)
            assertEquals(1, draft.clearCount)
            assertEquals(SessionState.Idle, sessionState.current)
        }

    @Test
    fun `a draft that cannot be cleared stops the restore before the rows`() =
        runTest {
            draft.clearFailure = IOException("draft file is read-only")

            val emissions = importer().invoke(encode(sampleDocument())).toList()

            assertEquals(
                ImportProgress.Failed(ImportError.LiveStateNotCleared("draft file is read-only")),
                emissions.last(),
            )
            assertNull("the database should not have been touched", backup.replaced)
            assertEquals(SessionState.Idle, sessionState.current)
            assertEquals("the template draft is cleared after the workout draft", 0, templateDraft.clearCount)
            assertTrue("the settings should not have been touched: $timeline", timeline.isEmpty())
            assertEquals(0, reminders.syncs)
        }

    @Test
    fun `the session is reset under the lifecycle lock`() =
        runTest {
            val transitionRunning = CompletableDeferred<Unit>()
            val transitionMayEnd = CompletableDeferred<Unit>()
            val transition = launch {
                sessionLock.withTransition {
                    transitionRunning.complete(Unit)
                    transitionMayEnd.await()
                }
            }
            transitionRunning.await()

            val restore = async { importer().invoke(encode(sampleDocument())).toList() }
            yieldUntilIdle()

            assertEquals(
                "the restore must wait for the transition before touching the session",
                SessionState.Active(sessionId = 7, startedAt = 1_000),
                sessionState.current,
            )
            assertNull(backup.replaced)

            transitionMayEnd.complete(Unit)
            transition.join()

            assertEquals(ImportProgress.Complete(sampleDocument().rowCount), restore.await().last())
            assertEquals(SessionState.Idle, sessionState.current)
        }

    @Test
    fun `a restore waits for whatever holds the backup lock`() =
        runTest {
            val holding = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val holder = launch {
                backupLock.exclusively {
                    holding.complete(Unit)
                    release.await()
                }
            }
            holding.await()

            val restore = async { importer().invoke(encode(sampleDocument())).toList() }
            yieldUntilIdle()

            assertNull("nothing may be written while the lock is held", backup.replaced)
            assertTrue("no setting may be written either: $timeline", timeline.isEmpty())

            release.complete(Unit)
            holder.join()

            assertEquals(ImportProgress.Complete(sampleDocument().rowCount), restore.await().last())
        }

    @Test
    fun `the backup lock is held until the settings are written`() =
        runTest {
            var lockedDuringSettings: Boolean? = null
            preferences.onClear = { lockedDuringSettings = backupLock.isHeld() }

            importer().invoke(encode(sampleDocument())).toList()

            assertEquals(true, lockedDuringSettings)
            assertFalse("the lock should be released at the end", backupLock.isHeld())
        }

    @Test
    fun `the settings are applied even if the restore is cancelled once the rows are in`() =
        runTest {
            val settingsStarted = CompletableDeferred<Unit>()
            val settingsMayContinue = CompletableDeferred<Unit>()
            preferences.onClear = {
                settingsStarted.complete(Unit)
                settingsMayContinue.await()
            }

            val restore = launch { importer().invoke(encode(sampleDocument())).toList() }
            settingsStarted.await()
            restore.cancel()
            settingsMayContinue.complete(Unit)
            restore.join()

            assertEquals(sampleDocument(), backup.replaced)
            assertTrue("every setter should have run: $timeline", "setOnboardingCompleted" in timeline)
            assertEquals(1, reminders.syncs)
        }

    @Test
    fun `the settings are applied even if the restore is cancelled as the rows commit`() =
        runTest {
            lateinit var restore: Job
            backup.onCommitted = {
                restore.cancel()
                yield()
            }

            restore = launch { importer().invoke(encode(sampleDocument())).toList() }
            restore.join()

            assertEquals(sampleDocument(), backup.replaced)
            assertTrue("every setter should have run: $timeline", "setOnboardingCompleted" in timeline)
            assertEquals(1, reminders.syncs)
        }

    @Test
    fun `a document that cannot be read is reported as an IO failure`() =
        runTest {
            val emissions = importer().invoke { throw IOException("permission denied") }.toList()

            assertEquals(ImportProgress.Failed(ImportError.IoFailure("permission denied")), emissions.last())
            assertUntouched()
        }

    @Test
    fun `an unexpected failure is not reported as a bad backup`() =
        runTest {
            backup.replaceFailure = IllegalStateException("a bug")

            val failure = runCatching { importer().invoke(encode(sampleDocument())).toList() }.exceptionOrNull()

            assertTrue("expected the bug to propagate, got $failure", failure is IllegalStateException)
        }

    @Test
    fun `an empty document empties the database`() =
        runTest {
            val emissions = importer().invoke(encode(emptyDocument())).toList()

            assertEquals(ImportProgress.Complete(rowsWritten = 0), emissions.last())
            assertEquals(emptyDocument(), backup.replaced)
        }

    @Test
    fun `a restore rolls the drops of the levels it reached and had not rolled, stamped now`() =
        runTest {
            val unlocks = FakeUnlockRepository()
            val gamification = FakeGamificationRepository().apply { addXp(0) { 3 } }

            val emissions = importer(RollDropsUseCase(gamification, unlocks, MutableClock(now = RESTORED_AT)))
                .invoke(encode(sampleDocument()))
                .toList()

            assertEquals(ImportProgress.Complete(rowsWritten = sampleDocument().rowCount), emissions.last())
            assertEquals(listOf("level:2", "level:3"), unlocks.claimed.keys.toList())
            assertTrue(unlocks.claimed.values.all { it.rolledAt == RESTORED_AT })
        }

    @Test
    fun `a drop roll that fails does not fail the restore`() =
        runTest {
            val failing = object : UnlockRepository by FakeUnlockRepository() {
                override suspend fun claimedEvents(): Set<String> = throw IOException("unreadable")
            }
            val gamification = FakeGamificationRepository().apply { addXp(0) { 3 } }

            val emissions = importer(RollDropsUseCase(gamification, failing)).invoke(encode(sampleDocument())).toList()

            assertEquals(ImportProgress.Complete(rowsWritten = sampleDocument().rowCount), emissions.last())
        }

    private fun importer(rollDrops: RollDropsUseCase? = null) =
        ImportUseCase(
            backupRepository = backup,
            userPreferencesRepository = preferences,
            inProgressSessionRepository = draft,
            templateDraftRepository = templateDraft,
            sessionStateRepository = sessionState,
            backgroundRestTimer = restTimer,
            idleSessionMonitor = idleMonitor,
            reminderScheduler = reminders,
            backupLock = backupLock,
            sessionLock = sessionLock,
            rollDrops = rollDrops,
        )

    /** Lets every coroutine the test has started run as far as it can before the next assertion. */
    private suspend fun yieldUntilIdle() = repeat(YIELDS) { yield() }

    /** Whether something holds this lock now: true if a zero-length attempt to take it fails. */
    private suspend fun BackupLock.isHeld(): Boolean = withTimeoutOrNull(1) { exclusively { } } == null

    /** [document] as the use case takes it: bytes to be opened, never a string it holds. */
    private fun encode(document: ExportDocument) = text(document).asSource()

    private fun text(document: ExportDocument) = json.encodeToString(ExportDocument.serializer(), document)

    private fun failure(emissions: List<ImportProgress>): ImportError =
        (emissions.last() as ImportProgress.Failed).error

    /** Nothing written, nothing cleared: what every refusal before the wipe has to leave behind. */
    private fun assertUntouched() {
        assertNull("the database should not have been touched", backup.replaced)
        assertEquals("the draft should not have been cleared", 0, draft.clearCount)
        assertEquals("the template draft should not have been cleared", 0, templateDraft.clearCount)
        assertEquals(
            "the session should not have been ended",
            SessionState.Active(sessionId = 7, startedAt = 1_000),
            sessionState.current,
        )
        assertTrue("the settings should not have been touched: $timeline", timeline.isEmpty())
        assertEquals("the rest should have been left alone", emptyList<BackgroundRest?>(), restTimer.published)
        assertEquals("the idle nudge should have been left alone", 0, idleMonitor.disarms)
    }

    private fun emptyDocument() =
        ExportDocument(exportedAt = 1, appVersion = "1.0-debug", preferences = samplePreferences())

    private companion object {

        /** More than the handful of suspension points between an import starting and its first write. */
        const val YIELDS = 50

        /** What the clock reads when a restore rolls its drops. */
        const val RESTORED_AT = 1_790_000_000_000L
    }
}

/** The rest as the operating system holds it, as a list of what it was told. */
private class CountingRestTimer : BackgroundRestTimer {
    val published = mutableListOf<BackgroundRest?>()

    override suspend fun set(rest: BackgroundRest?) {
        published += rest
    }
}

/** The idle nudge, as a count of the times it was taken down. */
private class CountingIdleMonitor : IdleSessionMonitor {
    var disarms = 0
        private set

    override suspend fun arm() = error("a restore never arms the nudge")

    override suspend fun disarm() {
        disarms++
    }
}

/** The [timeline] entry [TimelineReminderScheduler] writes. */
private const val SYNC = "sync"

/** A [ReminderScheduler] that counts syncs and writes them into the shared call log. */
private class TimelineReminderScheduler(private val timeline: MutableList<String>) : ReminderScheduler {
    var syncs = 0
        private set

    /** Thrown by [sync] after it is counted, when set: the alarms that could not be re-armed. */
    var failure: Throwable? = null

    override suspend fun sync() {
        syncs++
        timeline += SYNC
        failure?.let { throw it }
    }

    override fun isExact(): Boolean = true
}

/** [FakeUserPreferencesRepository] with a call log and a failure switch. */
private class RecordingUserPreferencesRepository(private val timeline: MutableList<String>) :
    UserPreferencesRepository {

    private val delegate = FakeUserPreferencesRepository()

    /** Thrown by every setter. */
    var failure: Exception? = null

    /** Run as [clear] begins. */
    var onClear: (suspend () -> Unit)? = null

    override fun observe(): Flow<UserPreferences> = delegate.observe()

    override suspend fun setUnitSystem(unitSystem: UnitSystem) =
        record("setUnitSystem") { delegate.setUnitSystem(unitSystem) }

    override suspend fun setTheme(theme: ThemePreference) = record("setTheme") { delegate.setTheme(theme) }

    override suspend fun setDefaultRestDuration(duration: Duration) =
        record("setDefaultRestDuration") { delegate.setDefaultRestDuration(duration) }

    override suspend fun setBarWeight(barWeight: Long) = record("setBarWeight") { delegate.setBarWeight(barWeight) }

    override suspend fun setPlateInventory(inventory: PlateInventory?) =
        record("setPlateInventory") { delegate.setPlateInventory(inventory) }

    override suspend fun setPlatePairs(
        weight: Long,
        pairs: Int,
    ) = record("setPlatePairs") { delegate.setPlatePairs(weight, pairs) }

    override suspend fun setTrainingGoal(trainingGoal: TrainingGoal) =
        record("setTrainingGoal") { delegate.setTrainingGoal(trainingGoal) }

    override suspend fun setFitnessLevel(fitnessLevel: FitnessLevel) =
        record("setFitnessLevel") { delegate.setFitnessLevel(fitnessLevel) }

    override suspend fun setCustomRepRange(range: RepRange) =
        record("setCustomRepRange") { delegate.setCustomRepRange(range) }

    override suspend fun setCustomIncrement(milligrams: Long?) =
        record("setCustomIncrement") { delegate.setCustomIncrement(milligrams) }

    override suspend fun setOneRepMaxFormula(formula: OneRepMaxFormula) =
        record("setOneRepMaxFormula") { delegate.setOneRepMaxFormula(formula) }

    override suspend fun setWarmupSuggestions(enabled: Boolean) =
        record("setWarmupSuggestions") { delegate.setWarmupSuggestions(enabled) }

    override suspend fun setAutoOpenRestTimer(enabled: Boolean) =
        record("setAutoOpenRestTimer") { delegate.setAutoOpenRestTimer(enabled) }

    override suspend fun setWeeklyWorkoutGoal(goal: Int) =
        record("setWeeklyWorkoutGoal") { delegate.setWeeklyWorkoutGoal(goal) }

    override suspend fun setOnboardingCompleted(completed: Boolean) =
        record("setOnboardingCompleted") { delegate.setOnboardingCompleted(completed) }

    override suspend fun setNotificationEnabled(
        kind: NotificationKind,
        enabled: Boolean,
    ) = record("setNotificationEnabled") { delegate.setNotificationEnabled(kind, enabled) }

    override suspend fun setNotificationPermissionRequested() =
        record("setNotificationPermissionRequested") { delegate.setNotificationPermissionRequested() }

    override suspend fun setReminderDay(
        day: DayOfWeek,
        enabled: Boolean,
    ) = record("setReminderDay") { delegate.setReminderDay(day, enabled) }

    override suspend fun setReminderTime(time: LocalTime) = record("setReminderTime") { delegate.setReminderTime(time) }

    override suspend fun clear() {
        onClear?.invoke()
        record("clear") { delegate.clear() }
    }

    private suspend fun record(
        name: String,
        write: suspend () -> Unit,
    ) {
        timeline += name
        failure?.let { throw it }
        write()
    }
}
