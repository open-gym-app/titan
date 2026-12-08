package com.titan.core.data.di

import com.titan.core.data.backup.WorkManagerAutoBackupScheduler
import com.titan.core.data.healthconnect.DataStoreHealthConnectVersions
import com.titan.core.data.importer.WorkManagerHistoryImportRunner
import com.titan.core.data.repository.AutoBackupRepositoryImpl
import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.data.repository.ExerciseRepositoryImpl
import com.titan.core.data.repository.GamificationRepositoryImpl
import com.titan.core.data.repository.HistoryImportRepositoryImpl
import com.titan.core.data.repository.InProgressSessionRepositoryImpl
import com.titan.core.data.repository.LocalDataRepositoryImpl
import com.titan.core.data.repository.PersonalRecordRepositoryImpl
import com.titan.core.data.repository.ProgressPhotoRepositoryImpl
import com.titan.core.data.repository.SessionRepositoryImpl
import com.titan.core.data.repository.SessionStateRepositoryImpl
import com.titan.core.data.repository.TemplateDraftRepositoryImpl
import com.titan.core.data.repository.TemplateRepositoryImpl
import com.titan.core.data.repository.UserPreferencesRepositoryImpl
import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.importer.HistoryImportRunner
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.HistoryImportRepository
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import com.titan.core.domain.repository.ProgressPhotoRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.repository.TemplateDraftRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject
import javax.inject.Provider

/**
 * That every domain repository contract resolves to exactly one `:core:data`
 * implementation through the real Hilt graph.
 *
 * Worth a test of its own because nothing else catches a missing binding yet:
 * Dagger only reports one when something reaches it, and no ViewModel exists to
 * reach these. Without this, the first screen wired up in M4 would be where the
 * graph is discovered to be broken.
 *
 * Injected as [Provider]s so the scope assertions below can ask the graph for an
 * instance *twice*, which is the only way to tell a `@Singleton` binding from an
 * unscoped one — a plain injected field is handed over once and would make
 * `assertSame` compare a reference with itself.
 *
 * Resolving these costs nothing beyond the graph: `Room.databaseBuilder().build()`
 * does not open the file, so `get()` on the Room-backed repositories constructs
 * them without running a query or the catalogue seed, which is a DAO test's job.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = HiltTestApplication::class, manifest = Config.NONE)
class RepositoryBindingsTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject
    lateinit var exerciseRepository: Provider<ExerciseRepository>

    @Inject
    lateinit var sessionRepository: Provider<SessionRepository>

    @Inject
    lateinit var templateRepository: Provider<TemplateRepository>

    @Inject
    lateinit var sessionStateRepository: Provider<SessionStateRepository>

    @Inject
    lateinit var inProgressSessionRepository: Provider<InProgressSessionRepository>

    @Inject
    lateinit var templateDraftRepository: Provider<TemplateDraftRepository>

    @Inject
    lateinit var userPreferencesRepository: Provider<UserPreferencesRepository>

    @Inject
    lateinit var localDataRepository: Provider<LocalDataRepository>

    @Inject
    lateinit var personalRecordRepository: Provider<PersonalRecordRepository>

    @Inject
    lateinit var gamificationRepository: Provider<GamificationRepository>

    @Inject
    lateinit var backupRepository: Provider<BackupRepository>

    @Inject
    lateinit var autoBackupRepository: Provider<AutoBackupRepository>

    @Inject
    lateinit var progressPhotoRepository: Provider<ProgressPhotoRepository>

    @Inject
    lateinit var historyImportRepository: Provider<HistoryImportRepository>

    // Not a repository, but bound the same way and resolvable for the same reason: nothing
    // reaches it until a toggle is flipped, so a missing binding would first be seen on a
    // device. Resolving it touches no WorkManager — see `WorkManagerAutoBackupScheduler`.
    @Inject
    lateinit var autoBackupScheduler: Provider<AutoBackupScheduler>

    // The same again for the import from another app: nothing reaches it until the import screen
    // opens, and resolving it touches no WorkManager — see `WorkManagerHistoryImportRunner`.
    @Inject
    lateinit var historyImportRunner: Provider<HistoryImportRunner>

    // Reached only from the Health Connect syncs' workers, so a missing binding would first be
    // seen on a device that had connected it.
    @Inject
    lateinit var healthConnectVersions: Provider<HealthConnectVersions>

    @Before
    fun inject() {
        hilt.inject()
    }

    @Test
    fun `every repository contract is bound to its data-layer implementation`() {
        assertTrue(exerciseRepository.get() is ExerciseRepositoryImpl)
        assertTrue(sessionRepository.get() is SessionRepositoryImpl)
        assertTrue(templateRepository.get() is TemplateRepositoryImpl)
        assertTrue(sessionStateRepository.get() is SessionStateRepositoryImpl)
        assertTrue(inProgressSessionRepository.get() is InProgressSessionRepositoryImpl)
        assertTrue(templateDraftRepository.get() is TemplateDraftRepositoryImpl)
        assertTrue(userPreferencesRepository.get() is UserPreferencesRepositoryImpl)
        assertTrue(localDataRepository.get() is LocalDataRepositoryImpl)
        assertTrue(personalRecordRepository.get() is PersonalRecordRepositoryImpl)
        assertTrue(gamificationRepository.get() is GamificationRepositoryImpl)
        assertTrue(backupRepository.get() is BackupRepositoryImpl)
        assertTrue(autoBackupRepository.get() is AutoBackupRepositoryImpl)
        assertTrue(progressPhotoRepository.get() is ProgressPhotoRepositoryImpl)
        assertTrue(historyImportRepository.get() is HistoryImportRepositoryImpl)
        assertTrue(autoBackupScheduler.get() is WorkManagerAutoBackupScheduler)
        assertTrue(historyImportRunner.get() is WorkManagerHistoryImportRunner)
        assertTrue(healthConnectVersions.get() is DataStoreHealthConnectVersions)
    }

    @Test
    fun `the Health Connect version store is one shared instance, so its sequence is one sequence`() {
        // DataStore refuses two live instances over one file, and two sequences could hand out
        // the same version twice.
        assertSame(healthConnectVersions.get(), healthConnectVersions.get())
    }

    @Test
    fun `the import runner is one shared instance, so there is one WorkManager handle`() {
        assertSame(historyImportRunner.get(), historyImportRunner.get())
    }

    @Test
    fun `the session state is one shared instance across the app`() {
        // The binding that would still compile unscoped and be wrong at runtime:
        // two instances mean two disagreeing answers to "is a session running".
        assertSame(sessionStateRepository.get(), sessionStateRepository.get())
    }

    @Test
    fun `the draft store is one shared instance, so its write lock is one lock`() {
        assertSame(inProgressSessionRepository.get(), inProgressSessionRepository.get())
    }

    @Test
    fun `the preferences store is one shared instance, so there is one DataStore on the file`() {
        // DataStore refuses two live instances over one file, so an unscoped binding here
        // would not merely be wasteful — the second injection site would throw.
        assertSame(userPreferencesRepository.get(), userPreferencesRepository.get())
    }

    @Test
    fun `the auto-backup store is one shared instance, on a file of its own`() {
        // Scoped for the settings store's reason — DataStore refuses two live instances over
        // one file — and a *second* store at all because the schedule is not a user setting:
        // it is device-local, and it must not travel in an export. See `AutoBackupSchedule`.
        assertSame(autoBackupRepository.get(), autoBackupRepository.get())
    }
}
