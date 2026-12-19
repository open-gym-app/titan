package com.titan.core.data.di

import com.titan.core.domain.importer.HistoryParsers
import com.titan.core.domain.usecase.ApplyTemplateUseCase
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.FinishSessionUseCase
import com.titan.core.domain.usecase.GetTemplateSummariesUseCase
import com.titan.core.domain.usecase.ImportHistoryUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.RecordSessionEffortUseCase
import com.titan.core.domain.usecase.SetAutoBackupEnabledUseCase
import com.titan.core.domain.usecase.StartPlannedSessionUseCase
import com.titan.core.domain.usecase.StartSessionUseCase
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject
import javax.inject.Provider

/** That every use case a ViewModel injects can actually be built by the real graph. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = HiltTestApplication::class, manifest = Config.NONE)
class UseCaseBindingsTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject
    lateinit var startSession: Provider<StartSessionUseCase>

    @Inject
    lateinit var startPlannedSession: Provider<StartPlannedSessionUseCase>

    /** Reaches the body measurement history and the catalogue, to estimate the calories. */
    @Inject
    lateinit var finishSession: Provider<FinishSessionUseCase>

    @Inject
    lateinit var applyTemplate: Provider<ApplyTemplateUseCase>

    @Inject
    lateinit var templateSummaries: Provider<GetTemplateSummariesUseCase>

    @Inject
    lateinit var exportBackup: Provider<ExportUseCase>

    @Inject
    lateinit var importBackup: Provider<ImportUseCase>

    @Inject
    lateinit var recordEffort: Provider<RecordSessionEffortUseCase>

    @Inject
    lateinit var importHistory: Provider<ImportHistoryUseCase>

    @Inject
    lateinit var setAutoBackupEnabled: Provider<SetAutoBackupEnabledUseCase>

    @Inject
    lateinit var historyParsers: Provider<HistoryParsers>

    @Before
    fun inject() {
        hilt.inject()
    }

    @Test
    fun `the session lifecycle use cases resolve`() {
        assertNotNull(startSession.get())
        assertNotNull(startPlannedSession.get())
        assertNotNull(finishSession.get())
    }

    @Test
    fun `the template read use cases resolve`() {
        assertNotNull(applyTemplate.get())
        assertNotNull(templateSummaries.get())
    }

    @Test
    fun `recording a session's effort resolves`() {
        assertNotNull(recordEffort.get())
    }

    @Test
    fun `the backup use cases resolve`() {
        assertNotNull(exportBackup.get())
        assertNotNull(importBackup.get())
    }

    @Test
    fun `the import from another app resolves`() {
        assertNotNull(importHistory.get())
    }

    @Test
    fun `the import parsers are the supported ones`() {
        assertSame(HistoryParsers.SUPPORTED, historyParsers.get())
    }

    @Test
    fun `the auto-backup toggle resolves`() {
        assertNotNull(setAutoBackupEnabled.get())
    }
}
