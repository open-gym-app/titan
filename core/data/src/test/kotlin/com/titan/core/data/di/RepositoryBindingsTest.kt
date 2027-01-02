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
import com.titan.core.data.repository.PendingRewardsRepositoryImpl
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
import com.titan.core.domain.repository.PendingRewardsRepository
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
 * That every domain repository contract resolves to exactly one `:core:data` implementation through the real Hilt
 * graph.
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
    lateinit var pendingRewardsRepository: Provider<PendingRewardsRepository>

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

    @Inject
    lateinit var autoBackupScheduler: Provider<AutoBackupScheduler>

    @Inject
    lateinit var historyImportRunner: Provider<HistoryImportRunner>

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
        assertTrue(pendingRewardsRepository.get() is PendingRewardsRepositoryImpl)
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
        assertSame(healthConnectVersions.get(), healthConnectVersions.get())
    }

    @Test
    fun `the import runner is one shared instance, so there is one WorkManager handle`() {
        assertSame(historyImportRunner.get(), historyImportRunner.get())
    }

    @Test
    fun `the session state is one shared instance across the app`() {
        assertSame(sessionStateRepository.get(), sessionStateRepository.get())
    }

    @Test
    fun `the draft store is one shared instance, so its write lock is one lock`() {
        assertSame(inProgressSessionRepository.get(), inProgressSessionRepository.get())
    }

    @Test
    fun `the preferences store is one shared instance, so there is one DataStore on the file`() {
        assertSame(userPreferencesRepository.get(), userPreferencesRepository.get())
    }

    @Test
    fun `the auto-backup store is one shared instance, on a file of its own`() {
        assertSame(autoBackupRepository.get(), autoBackupRepository.get())
    }
}
