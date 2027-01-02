package com.titan.core.data.repository

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.titan.core.data.backup.AppBackupDirectory
import com.titan.core.data.backup.AutoBackupFiles
import com.titan.core.data.db.DefaultTemplates
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.bodyMeasurement
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.db.entity.ProgressPhotoEntity
import com.titan.core.data.db.exercise
import com.titan.core.data.db.personalRecord
import com.titan.core.data.db.session
import com.titan.core.data.db.sessionExercise
import com.titan.core.data.db.template
import com.titan.core.data.db.workoutSet
import com.titan.core.data.di.DATABASE_NAME
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.notification.AndroidBackgroundRestTimer
import com.titan.core.data.notification.AndroidIdleSessionMonitor
import com.titan.core.data.notification.AndroidNotifier
import com.titan.core.data.notification.AppForegroundState
import com.titan.core.data.notification.RestTimerBroadcasts
import com.titan.core.data.photo.ProgressPhotoFiles
import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.fake.FakeNotificationPermission
import com.titan.core.domain.fake.FakeRestSkipRequests
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.model.ActiveExercise
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.AppNotification
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.time.Clock
import com.titan.core.domain.timer.BackgroundRest
import com.titan.core.domain.timer.RestTimerSnapshot
import com.titan.core.domain.usecase.ExportUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The wipe behind settings' "delete all data", against all four real stores. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class LocalDataRepositoryImplTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var storeScope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var db: TitanDatabase

    private lateinit var userPreferencesRepository: UserPreferencesRepositoryImpl
    private lateinit var inProgressSessionRepository: InProgressSessionRepositoryImpl
    private lateinit var pendingRewardsRepository: PendingRewardsRepositoryImpl
    private lateinit var templateDraftRepository: TemplateDraftRepositoryImpl
    private lateinit var sessionStateRepository: SessionStateRepositoryImpl

    /** The reminder alarms, which a wipe has to take down with the settings that armed them. */
    private lateinit var reminderScheduler: RecordingReminderScheduler
    private lateinit var repository: LocalDataRepositoryImpl

    private val alarms: AlarmManager = context.getSystemService(AlarmManager::class.java)
    private val notifications: NotificationManager = context.getSystemService(NotificationManager::class.java)
    private lateinit var sessionRepository: SessionRepositoryImpl
    private lateinit var restTimer: AndroidBackgroundRestTimer
    private lateinit var idleSessionMonitor: AndroidIdleSessionMonitor
    private val backupFiles = AutoBackupFiles(AppBackupDirectory(context))

    /** The weekly backup's own store, over its own file, as `PlatformModule` builds it. */
    private lateinit var autoBackupStore: DataStore<Preferences>
    private lateinit var autoBackupRepository: AutoBackupRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, TitanDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(TitanDatabase.foreignKeysCallback)
            .addCallback(TitanDatabase.singleRowProgressCallback)
            .addCallback(TitanDatabase.trainingRollupCallback)
            .addCallback(TitanDatabase.seedCallback(context))
            .build()

        storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(scope = storeScope) {
            File(temporaryFolder.root, "user-preferences.preferences_pb")
        }

        userPreferencesRepository = UserPreferencesRepositoryImpl(dataStore)
        autoBackupStore = PreferenceDataStoreFactory.create(scope = storeScope) {
            File(temporaryFolder.root, "auto-backup.preferences_pb")
        }
        autoBackupRepository = AutoBackupRepositoryImpl(autoBackupStore)
        inProgressSessionRepository = InProgressSessionRepositoryImpl(context, Dispatchers.IO)
        pendingRewardsRepository = PendingRewardsRepositoryImpl(context, Dispatchers.IO)
        templateDraftRepository = TemplateDraftRepositoryImpl(context, Dispatchers.IO)
        sessionStateRepository = SessionStateRepositoryImpl()
        reminderScheduler = RecordingReminderScheduler()
        sessionRepository = SessionRepositoryImpl(db, SessionMapper(), SessionExerciseMapper(), WorkoutSetMapper())
        val notifier = AndroidNotifier(context, userPreferencesRepository, FakeNotificationPermission())
        restTimer = AndroidBackgroundRestTimer(context, notifier, InBackground)
        idleSessionMonitor = AndroidIdleSessionMonitor(context, sessionRepository, notifier, Clock { NOW })
        repository = LocalDataRepositoryImpl(
            database = db,
            userPreferencesRepository = userPreferencesRepository,
            inProgressSessionRepository = inProgressSessionRepository,
            pendingRewardsRepository = pendingRewardsRepository,
            templateDraftRepository = templateDraftRepository,
            sessionStateRepository = sessionStateRepository,
            backgroundRestTimer = restTimer,
            idleSessionMonitor = idleSessionMonitor,
            reminderScheduler = reminderScheduler,
            backupFiles = backupFiles,
            autoBackupRepository = autoBackupRepository,
            context = context,
            ioDispatcher = Dispatchers.IO,
        )
    }

    private val wipeUnderWay = File(context.noBackupFilesDir, LocalDataRepositoryImpl.WIPE_UNDER_WAY)

    @After
    fun tearDown() {
        wipeUnderWay.delete()
        db.close()
        storeScope.cancel()
        backupFiles.directory.deleteRecursively()
        ProgressPhotoFiles.directory(context).deleteRecursively()
    }

    @Test
    fun `a fresh install counts the default templates and nothing of the catalogue`() =
        runBlocking {
            assertEquals(DataFootprint(templates = DEFAULT_TEMPLATES), repository.observeFootprint().first())
        }

    @Test
    fun `the footprint counts the user's own rows, per kind`() =
        runBlocking {
            seedUserData()

            assertEquals(
                DataFootprint(
                    sessions = 1,
                    sets = 2,
                    templates = DEFAULT_TEMPLATES + 1,
                    personalRecords = 1,
                    customExercises = 1,
                    bodyMeasurements = 1,
                    firstSessionAt = FIRST_SESSION_AT,
                ),
                repository.observeFootprint().first(),
            )
        }

    @Test
    fun `the footprint dates the device to its oldest session`() =
        runBlocking {
            db.workoutSessionDao().insert(session(createdAt = FIRST_SESSION_AT, lastActiveAt = FIRST_SESSION_AT))
            db.workoutSessionDao().insert(session(createdAt = LATER_SESSION_AT, lastActiveAt = LATER_SESSION_AT))

            assertEquals(FIRST_SESSION_AT, repository.observeFootprint().first().firstSessionAt)
        }

    @Test
    fun `a device with no sessions has no date rather than the epoch`() =
        runBlocking {
            assertNull(repository.observeFootprint().first().firstSessionAt)
        }

    @Test
    fun `the size is measured against the database the app actually opens`() {
        assertEquals("titan.db", DATABASE_NAME)
        assertEquals(0L, runBlocking { repository.observeFootprint().first().databaseBytes })
    }

    @Test
    fun `a seeded exercise is not counted as the user's, a custom one is`() =
        runBlocking {
            db.exerciseDao().insert(exercise(name = "Not the user's", equipmentType = "CABLE"))
            db.exerciseDao().insert(ExerciseEntity(name = "Sandbag carry", isCustom = true))

            assertEquals(1, repository.observeFootprint().first().customExercises)
        }

    @Test
    fun `deleteAll leaves nothing of the user's behind`() =
        runBlocking {
            seedUserData()

            repository.deleteAll()

            assertEquals(DataFootprint(templates = DEFAULT_TEMPLATES), repository.observeFootprint().first())
        }

    @Test
    fun `deleteAll leaves no pet and no egg behind`() =
        runBlocking {
            val egg = db.collectedItemDao().insert(
                CollectedItemEntity(collectibleId = "pet_egg", source = "session_finished", acquiredAt = 1_000),
            )
            db.petDao().insert(PetEntity(speciesId = "iron_cub", hatchedFromItemId = egg, hatchedAt = 2_000))

            repository.deleteAll()

            assertEquals(0, db.petDao().count())
            assertTrue(db.collectedItemDao().observeRecent(limit = 10, excluding = emptyList()).first().isEmpty())
        }

    @Test
    fun `deleteAll brings back the default templates as a fresh install has them`() =
        runBlocking {
            val dao = db.workoutTemplateDao()
            val defaults = dao.getAll().first().map { it.name }
            val all = dao.getAll().first()
            dao.delete(all.first { it.name == "Legs" }.id)
            dao.update(all.first { it.name == "Push" }.copy(name = "My push"))
            dao.insert(template(name = "Mine"))

            repository.deleteAll()

            assertEquals(defaults, dao.getAll().first().map { it.name })
        }

    @Test
    fun `deleteAll restores the seeded catalogue it had to clear`() =
        runBlocking {
            val seededBefore = db.exerciseDao().getAll().first().size
            val muscleGroupsBefore = db.muscleGroupDao().getAll().first().size
            db.exerciseDao().insert(ExerciseEntity(name = "Sandbag carry", isCustom = true))

            repository.deleteAll()

            assertEquals(seededBefore, db.exerciseDao().getAll().first().size)
            assertEquals(muscleGroupsBefore, db.muscleGroupDao().getAll().first().size)
            assertTrue(db.exerciseDao().getAll().first().none { it.name == "Sandbag carry" })
        }

    @Test
    fun `deleteAll puts every setting back to its default`() =
        runBlocking {
            userPreferencesRepository.setTheme(ThemePreference.DARK)
            userPreferencesRepository.setUnitSystem(UnitSystem.IMPERIAL)
            userPreferencesRepository.setDefaultRestDuration(240.seconds)
            userPreferencesRepository.setOnboardingCompleted(true)
            assertNotEquals(UserPreferences(), userPreferencesRepository.observe().first())

            repository.deleteAll()

            assertEquals(UserPreferences(), userPreferencesRepository.observe().first())
        }

    @Test
    fun `deleteAll takes the reminder's alarms down with the settings that armed them`() =
        runBlocking {
            userPreferencesRepository.setNotificationEnabled(NotificationKind.REMINDERS, enabled = true)

            repository.deleteAll()

            assertEquals(1, reminderScheduler.syncs)
        }

    @Test
    fun `deleteAll discards the in-progress draft and returns the session state to Idle`() =
        runBlocking {
            inProgressSessionRepository.save(draft())
            pendingRewardsRepository.save(SessionRef(sessionId = 7, createdAt = 1_000))
            sessionStateRepository.update(SessionState.Active(sessionId = 7, startedAt = 1_000))

            repository.deleteAll()

            assertNull(inProgressSessionRepository.load())
            assertNull(pendingRewardsRepository.load())
            assertEquals(SessionState.Idle, sessionStateRepository.observe().first())
        }

    @Test
    fun `deleteAll waits for an export that is writing, which keeps the history from before it`() =
        runBlocking {
            seedUserData()
            sessionStateRepository.update(SessionState.Active(sessionId = 7, startedAt = 1_000))
            val export = ExportUseCase(
                backupRepository = BackupRepositoryImpl(db, Dispatchers.IO),
                userPreferencesRepository = userPreferencesRepository,
            )
            val exportStarted = CompletableDeferred<Unit>()
            val exportMayFinish = CountDownLatch(1)
            val text = StringBuilder()

            val exporting = launch(Dispatchers.IO) {
                val sink = ExportSink { chunk ->
                    exportStarted.complete(Unit)
                    exportMayFinish.await()
                    text.append(chunk)
                }
                export(sink, "1.0-test").collect()
            }
            exportStarted.await()
            val deleting = launch(Dispatchers.IO) { repository.deleteAll() }
            val stateWhileExporting = try {
                delay(WAIT_FOR_A_WIPE_MS)
                deleting.isActive to sessionStateRepository.observe().first()
            } finally {
                exportMayFinish.countDown()
            }
            exporting.join()
            deleting.join()

            assertTrue("the wipe should have been waiting for the export", stateWhileExporting.first)
            assertEquals(
                "the wipe must not have started — not even on the session state",
                SessionState.Active(sessionId = 7, startedAt = 1_000),
                stateWhileExporting.second,
            )

            val exported = (ExportFormat.decode { text.toString().byteInputStream() } as ExportFormat.Decoded.Success)
            assertEquals("the file holds the history from before the wipe", 1, exported.document.workoutSession.size)
            assertEquals(DataFootprint(templates = DEFAULT_TEMPLATES), repository.observeFootprint().first())
        }

    @Test
    fun `a deleteAll cancelled while it waits for a backup deletes nothing`() =
        runBlocking {
            seedUserData()
            val before = repository.observeFootprint().first()
            val holding = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val backup = launch {
                BackupLock.SHARED.exclusively {
                    holding.complete(Unit)
                    release.await()
                }
            }
            holding.await()

            try {
                val deleting = launch(Dispatchers.IO) { repository.deleteAll() }
                delay(WAIT_FOR_A_WIPE_MS)
                deleting.cancelAndJoin()
            } finally {
                release.complete(Unit)
            }
            backup.join()

            assertEquals(before, repository.observeFootprint().first())
        }

    @Test
    fun `a wipe is idempotent`() =
        runBlocking {
            seedUserData()

            repository.deleteAll()
            repository.deleteAll()

            assertEquals(DataFootprint(templates = DEFAULT_TEMPLATES), repository.observeFootprint().first())
            assertEquals(UserPreferences(), userPreferencesRepository.observe().first())
        }

    @Test
    fun `a wipe the process died in is run again, once`() =
        runBlocking {
            seedUserData()
            userPreferencesRepository.setTheme(ThemePreference.DARK)
            wipeUnderWay.writeText("")

            repository.finishInterruptedDelete()

            assertEquals(DataFootprint(templates = DEFAULT_TEMPLATES), repository.observeFootprint().first())
            assertEquals(UserPreferences(), userPreferencesRepository.observe().first())
            assertFalse(wipeUnderWay.exists())

            seedUserData()
            val before = repository.observeFootprint().first()
            repository.finishInterruptedDelete()
            assertEquals(before, repository.observeFootprint().first())
        }

    @Test
    fun `a mark that can't be read still finishes the wipe, and is removed`() =
        runBlocking {
            seedUserData()
            wipeUnderWay.writeText("")
            assertTrue("precondition: the mark is unreadable", wipeUnderWay.setReadable(false))

            repository.finishInterruptedDelete()

            assertEquals(DataFootprint(templates = DEFAULT_TEMPLATES), repository.observeFootprint().first())
            assertFalse(wipeUnderWay.exists())
        }

    @Test
    fun `an interrupted wipe that fails when run again is not tried a third time`() =
        runBlocking {
            wipeUnderWay.writeText("")
            reminderScheduler.failure = IOException("the alarms are gone")
            assertTrue(runCatching { repository.finishInterruptedDelete() }.isFailure)
            assertFalse(wipeUnderWay.exists())

            seedUserData()
            val before = repository.observeFootprint().first()
            repository.finishInterruptedDelete()

            assertEquals(before, repository.observeFootprint().first())
        }

    @Test
    fun `a wipe still running in this process is not run again after it`() =
        runBlocking {
            seedUserData()
            val before = repository.observeFootprint().first()
            wipeUnderWay.writeText("")
            val holding = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val running = launch {
                BackupLock.SHARED.exclusively {
                    holding.complete(Unit)
                    release.await()
                    wipeUnderWay.delete()
                }
            }
            holding.await()

            val finishing = launch(Dispatchers.IO) { repository.finishInterruptedDelete() }
            try {
                delay(WAIT_FOR_A_WIPE_MS)
                assertTrue("it should wait for the running wipe", finishing.isActive)
            } finally {
                release.complete(Unit)
            }
            running.join()
            finishing.join()

            assertEquals(before, repository.observeFootprint().first())
        }

    @Test
    fun `the wipe is marked as under way until its end, whether it succeeds or fails`() =
        runBlocking {
            val marked = mutableListOf<Boolean>()
            reminderScheduler.onSync = { marked += wipeUnderWay.exists() }

            repository.deleteAll()
            assertFalse(wipeUnderWay.exists())

            reminderScheduler.failure = IOException("the alarms are gone")
            assertTrue(runCatching { repository.deleteAll() }.isFailure)
            assertFalse(wipeUnderWay.exists())
            assertEquals(listOf(true, true), marked)
        }

    @Test
    fun `deleteAll takes the rest's note and alarm down`() =
        runBlocking {
            val sessionId = startWorkout()
            restTimer.set(runningRest(sessionId))
            assertTrue("precondition: the rest is in the shade", notifications.activeNotifications.isNotEmpty())
            assertTrue("precondition: the rest has an alarm", shadowOf(alarms).scheduledAlarms.isNotEmpty())

            repository.deleteAll()

            assertEquals(emptyList<String>(), showing())
            assertEquals(emptyList<Any>(), shadowOf(alarms).scheduledAlarms)
        }

    @Test
    fun `deleteAll takes a paused rest's note down`() =
        runBlocking {
            val sessionId = startWorkout()
            restTimer.set(runningRest(sessionId).copy(rest = RestTimerSnapshot.Paused(45.seconds, 90.seconds)))
            assertTrue("precondition: the paused rest is in the shade", notifications.activeNotifications.isNotEmpty())

            repository.deleteAll()

            assertEquals(emptyList<String>(), showing())
        }

    @Test
    fun `deleteAll takes the idle nudge and its alarm down`() =
        runBlocking {
            userPreferencesRepository.setNotificationEnabled(NotificationKind.SESSION, enabled = true)
            startWorkout()
            idleSessionMonitor.arm()
            AndroidNotifier(context, userPreferencesRepository, FakeNotificationPermission()).post(
                AppNotification(kind = NotificationKind.SESSION, title = "Still training?", body = "Nothing since"),
            )
            assertTrue("precondition: the nudge is in the shade", notifications.activeNotifications.isNotEmpty())
            assertTrue("precondition: the nudge has an alarm", shadowOf(alarms).scheduledAlarms.isNotEmpty())

            repository.deleteAll()

            assertEquals(emptyList<String>(), showing())
            assertEquals(emptyList<Any>(), shadowOf(alarms).scheduledAlarms)
        }

    @Test
    fun `an expiry that arrives after deleteAll posts nothing`() =
        runBlocking {
            val sessionId = startWorkout()
            restTimer.set(runningRest(sessionId))
            val expiry = pendingExpiry()

            repository.deleteAll()
            restTimerBroadcasts().handle(expiry)

            assertEquals(emptyList<String>(), showing())
        }

    @Test
    fun `deleteAll deletes every progress photo, its row and its file`() =
        runBlocking {
            val directory = ProgressPhotoFiles.directory(context).apply { mkdirs() }
            val photo = File(directory, "a.jpg").apply { writeText("jpeg") }
            val scratch = File(directory, "b.jpg.tmp").apply { writeText("half") }
            db.progressPhotoDao().insert(ProgressPhotoEntity(fileName = "a.jpg", takenAt = 1, createdAt = 1))
            assertEquals(1, repository.observeFootprint().first().progressPhotos)

            repository.deleteAll()

            assertFalse(photo.exists())
            assertFalse(scratch.exists())
            assertEquals(0, repository.observeFootprint().first().progressPhotos)
        }

    @Test
    fun `deleteAll deletes every backup file, finished or not`() =
        runBlocking {
            val directory = backupFiles.directory.apply { mkdirs() }
            val written = listOf(
                "titan-auto-2026-11-01.json",
                "titan-auto-2026-11-08.json.tmp",
                "titan-backup-2026-11-09-1432.json",
                "titan-backup-2026-11-09-1433.json.tmp",
            ).map { File(directory, it).apply { writeText("{}") } }
            assertTrue(written.all(File::exists))

            repository.deleteAll()

            assertEquals(emptyList<String>(), directory.listFiles().orEmpty().map { it.name })
        }

    @Test
    fun `a backup that will not delete is reported after the settings and alarms are reset`() =
        runBlocking {
            val locked = File(backupFiles.directory, "locked").apply { mkdirs() }
            File(locked, "titan-auto-2026-11-01.json").writeText("{}")
            check(locked.setWritable(false)) { "could not make $locked read-only" }
            userPreferencesRepository.setUnitSystem(UnitSystem.IMPERIAL)
            userPreferencesRepository.setNotificationEnabled(NotificationKind.REMINDERS, enabled = true)
            autoBackupRepository.recordSuccess(at = NOW, isRestorable = true)
            try {
                val failure = runCatching { repository.deleteAll() }.exceptionOrNull()

                assertTrue("expected the stuck file to be reported, got $failure", failure is IOException)
                assertEquals(UserPreferences(), userPreferencesRepository.observe().first())
                assertEquals(AutoBackupSchedule(enabled = false), autoBackupRepository.read())
                assertEquals(1, reminderScheduler.syncs)
            } finally {
                locked.setWritable(true)
            }
        }

    @Test
    fun `deleteAll deletes a backup written to internal storage while the external volume was away`() =
        runBlocking {
            val internal = File(context.filesDir, "backups").apply { mkdirs() }
            val written = File(internal, "titan-auto-2026-11-01.json").apply { writeText("{}") }
            assertTrue(written.exists())

            repository.deleteAll()

            assertEquals(emptyList<String>(), internal.listFiles().orEmpty().map { it.name })
        }

    @Test
    fun `deleteAll forgets past automatic backups and keeps the toggle`() =
        runBlocking {
            autoBackupRepository.setEnabled(true)
            autoBackupRepository.recordSuccess(at = NOW, isRestorable = false)
            autoBackupRepository.recordFailure(at = NOW + 1)

            repository.deleteAll()

            assertEquals(AutoBackupSchedule(enabled = true), autoBackupRepository.read())
        }

    @Test
    fun `a new session can be started after deleting data that held an id near the limit`() =
        runBlocking {
            db.workoutSessionDao().insert(session(isInProgress = false).copy(id = Long.MAX_VALUE))

            repository.deleteAll()

            val next = db.workoutSessionDao().insert(session(createdAt = NOW, lastActiveAt = NOW))
            assertEquals(1L, next)
        }

    private companion object {

        /** 2024-03-04. */
        const val FIRST_SESSION_AT = 1_709_510_400_000L

        const val LATER_SESSION_AT = 1_788_600_000_000L

        /** What the seed puts in `workout_template` before the user has done anything. */
        val DEFAULT_TEMPLATES = DefaultTemplates.all.size

        /**
         * How long a test gives a wipe that should be waiting to show it is not: long enough for one that was not held
         * back to have reset the session state many times over.
         */
        const val WAIT_FOR_A_WIPE_MS = 300L

        /** The test's wall clock: the workout starts now. */
        const val NOW = 1_762_000_000_000L
    }

    /** The titles in the shade, which say which note was left when one was. */
    private fun showing(): List<String> =
        notifications.activeNotifications.map {
            it.notification.extras.getCharSequence(
                Notification.EXTRA_TITLE,
            ).toString()
        }

    /** An in-progress session row, started [NOW], as a workout under way has. */
    private suspend fun startWorkout(): Long =
        db.workoutSessionDao().insert(session(createdAt = NOW, lastActiveAt = NOW))

    private fun runningRest(sessionId: Long) =
        BackgroundRest(
            sessionId = sessionId,
            exerciseName = "Bench press",
            setNumber = 3,
            rest = RestTimerSnapshot.Running(deadline = NOW + 90_000, total = 90.seconds),
            sessionCreatedAt = NOW,
        )

    /** The broadcast the rest's pending alarm would deliver, read off the scheduler. */
    @Suppress("DEPRECATION")
    private fun pendingExpiry(): Intent {
        val alarm = checkNotNull(shadowOf(alarms).peekNextScheduledAlarm()) { "no rest alarm is pending" }
        return shadowOf(checkNotNull(alarm.operation)).savedIntent
    }

    private fun restTimerBroadcasts() =
        RestTimerBroadcasts(restTimer, FakeRestSkipRequests(), inProgressSessionRepository, sessionRepository)

    /** One row of every kind the footprint counts. */
    private suspend fun seedUserData() {
        val exerciseId = db.exerciseDao().insert(ExerciseEntity(name = "Sandbag carry", isCustom = true))
        db.workoutTemplateDao().insert(template())
        val sessionId = db.workoutSessionDao().insert(
            session(isInProgress = false, createdAt = FIRST_SESSION_AT, lastActiveAt = FIRST_SESSION_AT),
        )
        val sessionExerciseId = db.sessionExerciseDao().insert(
            sessionExercise(sessionId = sessionId, exerciseId = exerciseId, position = 0),
        )
        val setId = db.workoutSetDao().insert(
            workoutSet(sessionExerciseId = sessionExerciseId, setNumber = 1, reps = 5, weight = 100_000_000),
        )
        db.workoutSetDao().insert(
            workoutSet(sessionExerciseId = sessionExerciseId, setNumber = 2, reps = 5, weight = 100_000_000),
        )
        db.personalRecordDao().insert(personalRecord(exerciseId = exerciseId, workoutSetId = setId))
        db.bodyMeasurementDao().insert(bodyMeasurement())
    }

    private fun draft() =
        ActiveSession(
            sessionId = 7,
            startedAt = 1_700_000_000_000,
            pausedDuration = 3.minutes,
            exercises = listOf(
                ActiveExercise(
                    exerciseId = 11,
                    sessionExerciseId = 21,
                    sets = listOf(
                        ActiveSet(
                            id = 31,
                            reps = 5,
                            weight = 100_000_000,
                            isCompleted = true,
                            completedAt = 1_700_000_060_000,
                        ),
                    ),
                ),
            ),
        )
}

/** The app away from the user. */
private object InBackground : AppForegroundState {
    override suspend fun isInForeground(): Boolean = false
}
