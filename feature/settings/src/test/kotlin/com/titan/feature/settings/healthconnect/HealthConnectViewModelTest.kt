package com.titan.feature.settings.healthconnect

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.domain.healthconnect.HealthConnectBackfillRunner
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectImportedBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.PerformedSet
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.MeasurementsToShare
import com.titan.core.domain.repository.SessionsToShare
import com.titan.core.domain.usecase.BackfillHealthConnectUseCase
import com.titan.core.domain.usecase.ImportBodyFromHealthConnectUseCase
import com.titan.core.domain.usecase.ImportFromHealthConnectUseCase
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import com.titan.core.domain.usecase.SyncToHealthConnectUseCase
import com.titan.feature.settings.FakeHealthConnect
import com.titan.feature.settings.afterProcessDeath
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The Health Connect screen's ViewModel: the conversation that grants access, and the two imports.
 *
 * The claim asserted hardest is that **the system dialog never comes before the rationale**: no
 * event but the rationale's "Continue" may raise the one-shot that launches it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HealthConnectViewModelTest {

    private val healthConnect = FakeHealthConnect()
    private val sessions = RecordingSessions()
    private val measurements = RecordingMeasurements()
    private val clock = 400L * 86_400_000L
    private val runner = FakeBackfillRunner()
    private val setsConsent = FakeSetsConsent()

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        HealthConnectViewModel(
            savedStateHandle = savedState,
            healthConnect = healthConnect,
            importFromHealthConnect = ImportFromHealthConnectUseCase(healthConnect, sessions) { clock },
            importBodyFromHealthConnect = ImportBodyFromHealthConnectUseCase(healthConnect, measurements) { clock },
            backfill = backfill(),
            backfillRunner = runner,
            setsConsent = setsConsent,
            clock = { clock },
        ).also { it.onEvent(HealthConnectEvent.Resumed) }

    // --- what is granted ------------------------------------------------------

    @Test
    fun `nothing is drawn until the grant has been read`() {
        val viewModel = HealthConnectViewModel(
            SavedStateHandle(),
            healthConnect,
            ImportFromHealthConnectUseCase(healthConnect, sessions) { clock },
            ImportBodyFromHealthConnectUseCase(healthConnect, measurements) { clock },
            backfill(),
            runner,
            setsConsent,
            { clock },
        )

        assertNull(viewModel.uiState.value.granted)
    }

    @Test
    fun `a user who never connected is offered the way in`() {
        val state = viewModel().uiState.value

        assertEquals(emptySet<HealthConnectAccess>(), state.granted)
        assertFalse(state.isConnected)
        assertEquals(setOf(FakeHealthConnect.READ, FakeHealthConnect.WRITE), state.permissions)
    }

    @Test
    fun `a grant made in Health Connect's settings shows on the way back`() {
        val viewModel = viewModel()

        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertTrue(viewModel.uiState.value.canWriteExercise)
        assertFalse(viewModel.uiState.value.canReadExercise)
    }

    @Test
    fun `Health Connect uninstalled underneath the screen is said, and nothing is granted`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        val viewModel = viewModel()

        healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertEquals(HealthConnectAvailability.NOT_INSTALLED, viewModel.uiState.value.availability)
        assertFalse(viewModel.uiState.value.isConnected)
    }

    @Test
    fun `a provider that will not answer reads as nothing granted rather than a crash`() {
        healthConnect.failure = IllegalStateException("provider died")

        assertEquals(emptySet<HealthConnectAccess>(), viewModel().uiState.value.granted)
    }

    // --- the rationale, then the dialog --------------------------------------------------

    @Test
    fun `connect opens the rationale and does not ask the system yet`() {
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)

        assertTrue(viewModel.uiState.value.rationaleOpen)
        assertFalse(viewModel.uiState.value.permissionRequest)
    }

    @Test
    fun `continuing from the rationale is what asks the system`() {
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.ConnectRequested)

        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)

        assertFalse(viewModel.uiState.value.rationaleOpen)
        assertTrue(viewModel.uiState.value.permissionRequest)

        viewModel.onEvent(HealthConnectEvent.PermissionRequestLaunched)

        assertFalse(viewModel.uiState.value.permissionRequest)
    }

    @Test
    fun `dismissing the rationale asks nothing`() {
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.ConnectRequested)

        viewModel.onEvent(HealthConnectEvent.RationaleDismissed)

        assertFalse(viewModel.uiState.value.rationaleOpen)
        assertFalse(viewModel.uiState.value.permissionRequest)
    }

    @Test
    fun `an open rationale survives a process death, and the system dialog is not relaunched`() {
        val handle = SavedStateHandle()
        val before = viewModel(handle)
        before.onEvent(HealthConnectEvent.ConnectRequested)

        val restored = viewModel(handle.afterProcessDeath())

        assertTrue(restored.uiState.value.rationaleOpen)
        assertFalse(restored.uiState.value.permissionRequest)
    }

    @Test
    fun `a granted request reads the grant back from Health Connect`() {
        val viewModel = viewModel()

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf(FakeHealthConnect.READ)))

        // Both, though the dialog reported one: the write was granted on an earlier visit.
        assertEquals(HealthConnectAccess.entries.toSet(), viewModel.uiState.value.granted)
        assertFalse(viewModel.uiState.value.refused)
    }

    @Test
    fun `a refusal is remembered, so the screen can point at Health Connect's settings`() {
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        assertTrue(viewModel.uiState.value.refused)
        assertFalse(viewModel.uiState.value.isConnected)
    }

    @Test
    fun `a grant made after a refusal clears it`() {
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertFalse(viewModel.uiState.value.refused)
    }

    @Test
    fun `a user connected for workouts alone is asked for the body figures`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_EXERCISE)
        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.lacksBodyAccess)

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("weight")))

        assertFalse(viewModel.uiState.value.lacksBodyAccess)
        assertFalse(viewModel.uiState.value.bodyRefused)
    }

    @Test
    fun `a body request that grants neither figure is remembered as refused`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_EXERCISE)
        val savedState = SavedStateHandle()
        val viewModel = viewModel(savedState)

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))
        // The resume that follows the dialog starts a read of its own; the refusal still holds.
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertTrue(viewModel.uiState.value.bodyRefused)
        assertTrue(viewModel(savedState).uiState.value.bodyRefused)
    }

    @Test
    fun `a body figure allowed after a body refusal clears it`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_WEIGHT)
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertFalse(viewModel.uiState.value.bodyRefused)
        assertFalse(viewModel.uiState.value.lacksBodyAccess)
    }

    @Test
    fun `a request with a body figure already allowed is not judged as a body request`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE, HealthConnectAccess.WRITE_WEIGHT)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        assertFalse(viewModel.uiState.value.bodyRefused)
        assertFalse(viewModel.uiState.value.lacksBodyAccess)
    }

    @Test
    fun `a user connected before the calories is asked for them, through the rationale`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED
        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.isConnected)
        assertTrue(viewModel.uiState.value.lacksCaloriesAccess)
        assertFalse(viewModel.uiState.value.canWriteCalories)

        // The calories row raises what "Connect" raises: the rationale first, never the dialog.
        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        assertTrue(viewModel.uiState.value.rationaleOpen)
        assertFalse(viewModel.uiState.value.permissionRequest)

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        viewModel.onEvent(HealthConnectEvent.PermissionRequestLaunched)
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("calories")))

        assertTrue(viewModel.uiState.value.canWriteCalories)
        assertFalse(viewModel.uiState.value.lacksCaloriesAccess)
        assertFalse(viewModel.uiState.value.caloriesRefused)
    }

    @Test
    fun `a calories request that comes back without them is remembered as refused`() {
        val workoutsAndBody = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED
        healthConnect.granted = workoutsAndBody
        val savedState = SavedStateHandle()
        val viewModel = viewModel(savedState)

        // Everything already granted is reported again; the calories are not among it.
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("exercise")))
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertTrue(viewModel.uiState.value.caloriesRefused)
        assertFalse(viewModel.uiState.value.refused)
        assertFalse(viewModel.uiState.value.bodyRefused)
        assertTrue(viewModel(savedState).uiState.value.caloriesRefused)
    }

    @Test
    fun `the calories allowed in Health Connect's settings after a refusal clear it`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))
        assertTrue(viewModel.uiState.value.caloriesRefused)

        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE) + CALORIES
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertFalse(viewModel.uiState.value.caloriesRefused)
        assertTrue(viewModel.uiState.value.canWriteCalories)
        assertTrue(viewModel.uiState.value.canReadCalories)
    }

    @Test
    fun `a request with the calories already allowed is not judged as a calories request`() {
        healthConnect.granted = CALORIES
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        assertFalse(viewModel.uiState.value.caloriesRefused)
    }

    @Test
    fun `a user who shares calories but connected before they were read is asked to read them`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED
        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.canWriteCalories)
        assertFalse(viewModel.uiState.value.canReadCalories)
        assertTrue(viewModel.uiState.value.lacksCaloriesAccess)

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        viewModel.onEvent(HealthConnectEvent.PermissionRequestLaunched)
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("calories")))

        assertTrue(viewModel.uiState.value.canReadCalories)
        assertFalse(viewModel.uiState.value.lacksCaloriesAccess)
        assertFalse(viewModel.uiState.value.caloriesRefused)
    }

    @Test
    fun `reading the calories refused while sharing them was allowed is remembered as refused`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - CALORIES
        val viewModel = viewModel()

        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("calories")))

        // The read row points at Health Connect's settings; the write row says the calories are shared.
        assertTrue(viewModel.uiState.value.caloriesRefused)
        assertTrue(viewModel.uiState.value.canWriteCalories)
        assertFalse(viewModel.uiState.value.canReadCalories)
    }

    @Test
    fun `a user connected before the heart rate is asked for it, through the rationale`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE
        val viewModel = viewModel()

        assertFalse(viewModel.uiState.value.canReadHeartRate)
        assertTrue(viewModel.uiState.value.lacksHeartRateAccess)
        // Everything else is as it was: the calories are not asked for again.
        assertFalse(viewModel.uiState.value.lacksCaloriesAccess)

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        assertTrue(viewModel.uiState.value.rationaleOpen)
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        viewModel.onEvent(HealthConnectEvent.PermissionRequestLaunched)
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("heart rate")))

        assertTrue(viewModel.uiState.value.canReadHeartRate)
        assertFalse(viewModel.uiState.value.lacksHeartRateAccess)
        assertFalse(viewModel.uiState.value.heartRateRefused)
    }

    @Test
    fun `a heart rate request that comes back without it is remembered as refused, and nothing else is`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("exercise")))

        assertTrue(viewModel.uiState.value.heartRateRefused)
        assertFalse(viewModel.uiState.value.caloriesRefused)
        assertFalse(viewModel.uiState.value.bodyRefused)
        assertFalse(viewModel.uiState.value.refused)
        assertTrue(viewModel.uiState.value.canReadCalories)
    }

    @Test
    fun `the heart rate allowed in Health Connect's settings after a refusal clears it`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("exercise")))
        assertTrue(viewModel.uiState.value.heartRateRefused)

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertFalse(viewModel.uiState.value.heartRateRefused)
        assertTrue(viewModel.uiState.value.canReadHeartRate)
    }

    @Test
    fun `a heart rate refusal survives a process death`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE
        val handle = SavedStateHandle()
        viewModel(handle).onEvent(HealthConnectEvent.PermissionResult(setOf("exercise")))

        val restored = viewModel(handle.afterProcessDeath())

        assertTrue(restored.uiState.value.heartRateRefused)
    }

    @Test
    fun `a request with the heart rate already allowed is not judged as a heart rate request`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_HEART_RATE)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        assertFalse(viewModel.uiState.value.heartRateRefused)
    }

    @Test
    fun `a user connected before distance, elevation and steps is asked for them, through the rationale`() {
        val setFigures = HealthConnectSetMetric.entries.map { it.writeAccess }.toSet()
        healthConnect.granted = HealthConnectAccess.entries.toSet() - setFigures
        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.writableSetFigures.isEmpty())
        assertTrue(viewModel.uiState.value.lacksSetFigureAccess)
        assertFalse(viewModel.uiState.value.lacksCaloriesAccess)

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        assertTrue(viewModel.uiState.value.rationaleOpen)
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        viewModel.onEvent(HealthConnectEvent.PermissionRequestLaunched)
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("distance", "elevation", "steps")))

        assertEquals(HealthConnectSetMetric.entries.toSet(), viewModel.uiState.value.writableSetFigures)
        assertFalse(viewModel.uiState.value.lacksSetFigureAccess)
        assertFalse(viewModel.uiState.value.setFiguresRefused)
    }

    @Test
    fun `steps refused while distance and elevation were allowed are remembered as refused, and nothing else is`() {
        val setFigures = HealthConnectSetMetric.entries.map { it.writeAccess }.toSet()
        healthConnect.granted = HealthConnectAccess.entries.toSet() - setFigures
        val viewModel = viewModel()

        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_STEPS
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("distance", "elevation")))

        // The steps row points at Health Connect's settings; the other two say they are shared.
        assertTrue(viewModel.uiState.value.setFiguresRefused)
        assertEquals(
            setOf(HealthConnectSetMetric.DISTANCE, HealthConnectSetMetric.ELEVATION_GAINED),
            viewModel.uiState.value.writableSetFigures,
        )
        assertFalse(viewModel.uiState.value.caloriesRefused)
        assertFalse(viewModel.uiState.value.heartRateRefused)
        assertFalse(viewModel.uiState.value.refused)
    }

    @Test
    fun `steps allowed in Health Connect's settings after a refusal clear it, and the refusal survives a process death`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_STEPS
        val handle = SavedStateHandle()
        viewModel(handle).onEvent(HealthConnectEvent.PermissionResult(setOf("exercise")))

        val restored = viewModel(handle.afterProcessDeath())
        assertTrue(restored.uiState.value.setFiguresRefused)

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        restored.onEvent(HealthConnectEvent.Resumed)

        assertFalse(restored.uiState.value.setFiguresRefused)
    }

    @Test
    fun `a request with every set figure already allowed is not judged as a set figure request`() {
        healthConnect.granted = HealthConnectSetMetric.entries.map { it.writeAccess }.toSet()
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        assertFalse(viewModel.uiState.value.setFiguresRefused)
    }

    @Test
    fun `an answer Health Connect vanished under is not judged once it is back`() {
        // The provider went away between the dialog's answer and the read of the grant: there was
        // nothing to judge then, and the answer must not be judged on a later resume either.
        healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED
        val viewModel = viewModel()
        healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf("exercise")))

        healthConnect.availability = HealthConnectAvailability.AVAILABLE
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertTrue(viewModel.uiState.value.lacksCaloriesAccess)
        assertFalse(viewModel.uiState.value.caloriesRefused)
    }

    @Test
    fun `a first request is not a calories request, so a refusal there is the first refusal`() {
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))

        assertTrue(viewModel.uiState.value.refused)
        assertFalse(viewModel.uiState.value.caloriesRefused)
        assertFalse(viewModel.uiState.value.lacksCaloriesAccess)
    }

    @Test
    fun `a dialog that cannot be opened is said, and the one-shot is cleared`() {
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)

        viewModel.onEvent(HealthConnectEvent.PermissionRequestFailed)

        assertFalse(viewModel.uiState.value.permissionRequest)
        assertEquals(HealthConnectMessage.RequestFailed, viewModel.uiState.value.message)
    }

    // --- the import ------------------------------------------------------------------

    @Test
    fun `an import reports how many workouts were new`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        healthConnect.records += record("run-1")
        healthConnect.records += record("run-2", startedAt = clock - 7_200_000L)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)

        assertEquals(HealthConnectMessage.Imported(2), viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.isImporting)
        assertEquals(2, sessions.inserted.size)
    }

    @Test
    fun `an import with the heart rate allowed brings each workout in with it`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.READ_HEART_RATE)
        healthConnect.records += record("run-1")
        healthConnect.heartRate = HealthConnectHeartRate(averageBpm = 148L, maxBpm = 176L)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)

        assertEquals(HealthConnectMessage.Imported(1), viewModel.uiState.value.message)
        assertEquals(148, sessions.inserted.single().heartRateAvg)
        assertEquals(176, sessions.inserted.single().heartRateMax)
    }

    @Test
    fun `a second tap while an import runs starts no second import`() =
        runTest {
            healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
            healthConnect.records += record("run-1")
            val viewModel = viewModel()
            sessions.gate = CompletableDeferred()

            viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)
            assertTrue(viewModel.uiState.value.isImporting)
            viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)
            sessions.gate!!.complete(Unit)

            assertEquals(1, sessions.batches)
            assertEquals(HealthConnectMessage.Imported(1), viewModel.uiState.value.message)
        }

    @Test
    fun `an import without the read permission does nothing`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)

        assertFalse(viewModel.uiState.value.isImporting)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `an import that fails says so`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        val viewModel = viewModel()
        healthConnect.failure = IllegalStateException("provider died")

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)

        assertEquals(HealthConnectMessage.ImportFailed, viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.isImporting)
    }

    @Test
    fun `an import the provider refuses reads the grant again`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        val viewModel = viewModel()
        healthConnect.failure = SecurityException("read access revoked")

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)

        assertEquals(HealthConnectMessage.ImportFailed, viewModel.uiState.value.message)
        // Read again, and the provider that refused answers nothing granted: the import row goes inert.
        assertFalse(viewModel.uiState.value.canReadExercise)
    }

    @Test
    fun `a message is shown once`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)

        viewModel.onEvent(HealthConnectEvent.MessageShown)

        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `both imports finishing before either message is shown keeps both messages`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.READ_WEIGHT)
        healthConnect.records += record("run-1")
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)
        viewModel.onEvent(HealthConnectEvent.BodyImportRequested)

        assertEquals(HealthConnectMessage.Imported(1), viewModel.uiState.value.message)
        viewModel.onEvent(HealthConnectEvent.MessageShown)
        assertEquals(HealthConnectMessage.ImportedMeasurements(0), viewModel.uiState.value.message)
        viewModel.onEvent(HealthConnectEvent.MessageShown)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `the same message waiting twice is shown once`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.READ_WEIGHT)
        val viewModel = viewModel()
        healthConnect.failure = IllegalStateException("provider died")

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)
        viewModel.onEvent(HealthConnectEvent.BodyImportRequested)

        assertEquals(HealthConnectMessage.ImportFailed, viewModel.uiState.value.message)
        viewModel.onEvent(HealthConnectEvent.MessageShown)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `the same message posted again after it was shown is a new message`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.READ_WEIGHT)
        val viewModel = viewModel()
        healthConnect.failure = IllegalStateException("provider died")

        viewModel.onEvent(HealthConnectEvent.WorkoutsImportRequested)
        val first = viewModel.uiState.value.messageId
        // Marked shown while its snackbar is still up, and the other import fails the same way.
        viewModel.onEvent(HealthConnectEvent.MessageShown)
        viewModel.onEvent(HealthConnectEvent.BodyImportRequested)

        assertEquals(HealthConnectMessage.ImportFailed, viewModel.uiState.value.message)
        assertNotEquals(first, viewModel.uiState.value.messageId)
    }

    // --- the body import --------------------------------------------------------------

    @Test
    fun `a body import reports how many measurements were new`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_WEIGHT, HealthConnectAccess.READ_BODY_FAT)
        healthConnect.bodyRecords += bodyRecord("w-1", HealthConnectBodyMetric.WEIGHT, 80_000_000L)
        healthConnect.bodyRecords += bodyRecord("f-1", HealthConnectBodyMetric.BODY_FAT, 180L)
        healthConnect.bodyRecords += bodyRecord("w-2", HealthConnectBodyMetric.WEIGHT, 79_800_000L, clock - 86_400_000L)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.BodyImportRequested)

        // The weight and body fat taken together are one entry.
        assertEquals(HealthConnectMessage.ImportedMeasurements(2), viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.isImportingBody)
        assertEquals(2, measurements.inserted.size)
    }

    @Test
    fun `a second tap while a body import runs starts no second import`() =
        runTest {
            healthConnect.granted = setOf(HealthConnectAccess.READ_WEIGHT)
            healthConnect.bodyRecords += bodyRecord("w-1", HealthConnectBodyMetric.WEIGHT, 80_000_000L)
            val viewModel = viewModel()
            measurements.gate = CompletableDeferred()

            viewModel.onEvent(HealthConnectEvent.BodyImportRequested)
            assertTrue(viewModel.uiState.value.isImportingBody)
            viewModel.onEvent(HealthConnectEvent.BodyImportRequested)
            measurements.gate!!.complete(Unit)

            assertEquals(1, measurements.batches)
            assertEquals(HealthConnectMessage.ImportedMeasurements(1), viewModel.uiState.value.message)
        }

    @Test
    fun `a body import the provider refuses reads the grant again`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_WEIGHT)
        val viewModel = viewModel()
        healthConnect.failure = SecurityException("read access revoked")

        viewModel.onEvent(HealthConnectEvent.BodyImportRequested)

        assertEquals(HealthConnectMessage.ImportFailed, viewModel.uiState.value.message)
        // Read again, and the provider that refused answers nothing granted: the import row goes inert.
        assertFalse(viewModel.uiState.value.canReadBody)
    }

    @Test
    fun `a body import without either read permission does nothing`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE, HealthConnectAccess.WRITE_WEIGHT)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.BodyImportRequested)

        assertFalse(viewModel.uiState.value.isImportingBody)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `the body figures are drawn by what each grant allows`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_BODY_FAT, HealthConnectAccess.READ_WEIGHT)
        val state = viewModel().uiState.value

        assertEquals(setOf(HealthConnectBodyMetric.BODY_FAT), state.writableBody)
        assertTrue(state.canReadBody)
        assertFalse(state.canWriteExercise)
        assertTrue(state.isConnected)
    }

    // --- disconnecting ---------------------------------------------------------------

    @Test
    fun `disconnecting revokes everything and draws the way back in`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.DisconnectRequested)

        assertEquals(1, healthConnect.revokeCount)
        assertFalse(viewModel.uiState.value.isConnected)
    }

    @Test
    fun `a disconnect that fails says so`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        val viewModel = viewModel()
        healthConnect.failure = IllegalStateException("provider died")

        viewModel.onEvent(HealthConnectEvent.DisconnectRequested)

        assertEquals(HealthConnectMessage.DisconnectFailed, viewModel.uiState.value.message)
    }

    @Test
    fun `from Android 14 the screen disconnects through Health Connect's settings`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        healthConnect.canRevokeAccess = false

        assertFalse(viewModel().uiState.value.canDisconnect)
    }

    @Test
    fun `a disconnect the app cannot make is ignored, not reported as failed`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        healthConnect.canRevokeAccess = false
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.DisconnectRequested)

        assertEquals(0, healthConnect.revokeCount)
        assertNull(viewModel.uiState.value.message)
        assertTrue(viewModel.uiState.value.isConnected)
    }

    // --- sharing past workouts --------------------------------------------------------

    @Test
    fun `granting everything shares nothing from the past until the user asks`() {
        val viewModel = viewModel()

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf(FakeHealthConnect.WRITE)))

        assertTrue(viewModel.uiState.value.isConnected)
        assertTrue(runner.started.isEmpty())
        assertNull(viewModel.uiState.value.backfillDialog)
    }

    @Test
    fun `asking opens the dialog with every range counted from one instant`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { from -> SessionsToShare(logged = if (from == 0L) 40 else 3, fromFiles = 2) }
        measurements.toShare = { 5 }
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        val dialog = viewModel.uiState.value.backfillDialog!!
        assertEquals(HealthConnectBackfillRange.LAST_30_DAYS, dialog.range)
        assertFalse(dialog.includeFileImports)
        assertEquals(HealthConnectBackfillCount(40, 2, 5), dialog.counts!![HealthConnectBackfillRange.EVERYTHING])
        assertEquals(HealthConnectBackfillRange.entries.map { it.startedFrom(clock) }, sessions.countReads)
    }

    @Test
    fun `the chosen range and file imports are what the run is started with, and the dialog closes`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { SessionsToShare(logged = 3, fromFiles = 2) }
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        viewModel.onEvent(HealthConnectEvent.BackfillRangeSelected(HealthConnectBackfillRange.LAST_YEAR))
        viewModel.onEvent(HealthConnectEvent.BackfillFileImportsToggled(include = true))
        viewModel.onEvent(HealthConnectEvent.BackfillConfirmed)

        val expected = HealthConnectBackfillRequest(
            startedFrom = HealthConnectBackfillRange.LAST_YEAR.startedFrom(clock),
            includeFileImports = true,
        )
        assertEquals(listOf(expected), runner.started)
        assertNull(viewModel.uiState.value.backfillDialog)
    }

    @Test
    fun `file imports only count towards the total when ticked`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { SessionsToShare(logged = 0, fromFiles = 4) }
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        viewModel.onEvent(HealthConnectEvent.BackfillConfirmed)
        assertTrue(runner.started.isEmpty())
        val state = viewModel.uiState.value
        assertEquals(0, state.backfillDialog!!.selectedTotal(state::shareable))

        viewModel.onEvent(HealthConnectEvent.BackfillFileImportsToggled(include = true))
        val ticked = viewModel.uiState.value
        assertEquals(4, ticked.backfillDialog!!.selectedTotal(ticked::shareable))
    }

    @Test
    fun `a range with nothing to share starts nothing`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        viewModel.onEvent(HealthConnectEvent.BackfillConfirmed)

        assertTrue(runner.started.isEmpty())
        assertTrue(viewModel.uiState.value.backfillDialog != null)
    }

    @Test
    fun `what a pass cannot write is not offered`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_WEIGHT)
        sessions.toShare = { SessionsToShare(logged = 9, fromFiles = 9) }
        measurements.toShare = { 2 }
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        val state = viewModel.uiState.value
        assertTrue(state.canShareHistory)
        assertEquals(HealthConnectBackfillCount(0, 0, 2), state.shareable(HealthConnectBackfillCount(9, 9, 2)))
        assertEquals(2, state.backfillDialog!!.selectedTotal(state::shareable))
        // Only the weight's write: an entry holding only a body fat is not offered.
        val split = HealthConnectBackfillCount(
            0,
            0,
            measurements = 3,
            measurementsWithWeight = 1,
            measurementsWithBodyFat = 2,
        )
        assertEquals(1, state.shareable(split).measurements)
    }

    @Test
    fun `nothing writable, or a run already going, opens no dialog`() {
        healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)
        assertFalse(viewModel.uiState.value.canShareHistory)
        assertNull(viewModel.uiState.value.backfillDialog)

        healthConnect.granted = HealthConnectAccess.entries.toSet()
        viewModel.onEvent(HealthConnectEvent.Resumed)
        runner.run.value = HealthConnectBackfillRun.Running(done = 1, total = 10, waiting = false)
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)
        assertNull(viewModel.uiState.value.backfillDialog)
    }

    @Test
    fun `dismissing the dialog starts nothing`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { SessionsToShare(logged = 3, fromFiles = 0) }
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        viewModel.onEvent(HealthConnectEvent.BackfillDismissed)
        viewModel.onEvent(HealthConnectEvent.BackfillConfirmed)

        assertNull(viewModel.uiState.value.backfillDialog)
        assertTrue(runner.started.isEmpty())
    }

    @Test
    fun `a count that fails closes the dialog and says so`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { error("disk") }
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        assertNull(viewModel.uiState.value.backfillDialog)
        assertEquals(HealthConnectMessage.BackfillCountFailed, viewModel.uiState.value.message)
    }

    @Test
    fun `the run is drawn as the runner reports it, and stopping it goes to the runner`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        val viewModel = viewModel()

        runner.run.value = HealthConnectBackfillRun.Running(done = 25, total = 140, waiting = true)
        assertEquals(runner.run.value, viewModel.uiState.value.backfill)

        viewModel.onEvent(HealthConnectEvent.BackfillStopRequested)
        assertEquals(1, runner.cancels)
    }

    @Test
    fun `a run that cannot be started or stopped says so, rather than crashing the screen`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { SessionsToShare(logged = 3, fromFiles = 0) }
        runner.failure = IllegalStateException("the work database is full")
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.BackfillRequested)

        viewModel.onEvent(HealthConnectEvent.BackfillConfirmed)
        assertEquals(HealthConnectMessage.BackfillStartFailed, viewModel.uiState.value.message)

        viewModel.onEvent(HealthConnectEvent.BackfillStopRequested)
        assertEquals(0, runner.cancels)
    }

    @Test
    fun `an open dialog survives process death with its choices, counted again`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { SessionsToShare(logged = 3, fromFiles = 1) }
        val savedState = SavedStateHandle()
        val first = viewModel(savedState)
        first.onEvent(HealthConnectEvent.BackfillRequested)
        first.onEvent(HealthConnectEvent.BackfillRangeSelected(HealthConnectBackfillRange.EVERYTHING))
        first.onEvent(HealthConnectEvent.BackfillFileImportsToggled(include = true))
        sessions.countReads.clear()

        val restored = viewModel(savedState.afterProcessDeath()).uiState.value.backfillDialog!!

        assertEquals(HealthConnectBackfillRange.EVERYTHING, restored.range)
        assertTrue(restored.includeFileImports)
        assertEquals(3, sessions.countReads.size)
        assertTrue(restored.counts != null)
    }

    @Test
    fun `a dialog restored while a run is going is closed, since its Share would start nothing`() {
        healthConnect.granted = HealthConnectAccess.entries.toSet()
        sessions.toShare = { SessionsToShare(logged = 3, fromFiles = 0) }
        val savedState = SavedStateHandle()
        viewModel(savedState).onEvent(HealthConnectEvent.BackfillRequested)
        runner.run.value = HealthConnectBackfillRun.Running(done = 1, total = 10, waiting = false)

        val restored = viewModel(savedState.afterProcessDeath())

        assertNull(restored.uiState.value.backfillDialog)
    }

    // --- sharing sets ------------------------------------------------------------------

    @Test
    fun `connecting through the rationale agrees to sharing sets`() {
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        // "Continue" alone is not connecting.
        assertFalse(setsConsent.given)
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        viewModel.onEvent(HealthConnectEvent.PermissionResult(setOf(FakeHealthConnect.WRITE)))

        assertTrue(setsConsent.given)
        assertTrue(viewModel.uiState.value.setsShared)
    }

    @Test
    fun `refusing the dialog after the rationale agrees to nothing, and a later grant does not either`() {
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        viewModel.onEvent(HealthConnectEvent.PermissionResult(emptySet()))
        // Allowed in Health Connect's own settings later, without the rationale.
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertFalse(setsConsent.given)
        assertFalse(viewModel.uiState.value.setsShared)
    }

    @Test
    fun `a sets dialog left up when the exercise write is taken back is closed`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        healthConnect.setsSupported = true
        val viewModel = viewModel()
        viewModel.onEvent(HealthConnectEvent.SetSharingRequested)

        healthConnect.granted = emptySet()
        viewModel.onEvent(HealthConnectEvent.Resumed)
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        viewModel.onEvent(HealthConnectEvent.Resumed)

        assertFalse(viewModel.uiState.value.setsDialogOpen)
    }

    @Test
    fun `a user already connected shares no sets until they say so, whatever else they grant`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        healthConnect.setsSupported = true
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)
        assertFalse(setsConsent.given)

        viewModel.onEvent(HealthConnectEvent.SetSharingRequested)
        assertTrue(viewModel.uiState.value.setsDialogOpen)
        assertFalse(setsConsent.given)

        viewModel.onEvent(HealthConnectEvent.SetSharingAccepted)
        assertTrue(setsConsent.given)
        assertFalse(viewModel.uiState.value.setsDialogOpen)

        viewModel.onEvent(HealthConnectEvent.SetSharingStopped)
        assertFalse(setsConsent.given)
        assertFalse(viewModel.uiState.value.setsShared)
    }

    @Test
    fun `a grant that could not be read does not agree to sharing sets`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        healthConnect.failure = IllegalStateException("provider gone")
        val viewModel = viewModel()
        assertEquals(emptySet<HealthConnectAccess>(), viewModel.uiState.value.granted)

        viewModel.onEvent(HealthConnectEvent.ConnectRequested)
        viewModel.onEvent(HealthConnectEvent.RationaleAccepted)

        assertFalse(setsConsent.given)
        assertFalse(viewModel.uiState.value.setsShared)
    }

    @Test
    fun `dismissing the sets dialog shares nothing`() {
        healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
        val viewModel = viewModel()

        viewModel.onEvent(HealthConnectEvent.SetSharingRequested)
        viewModel.onEvent(HealthConnectEvent.SetSharingDismissed)

        assertFalse(setsConsent.given)
        assertFalse(viewModel.uiState.value.setsDialogOpen)
    }

    // --- helpers -----------------------------------------------------------------------

    private fun backfill() =
        BackfillHealthConnectUseCase(
            healthConnect = healthConnect,
            sessions = sessions,
            measurements = measurements,
            syncSession = SyncToHealthConnectUseCase(healthConnect, sessions, { it }, setsConsent, clock = { clock }),
            syncBody = SyncBodyToHealthConnectUseCase(healthConnect, measurements) { it },
        )

    /** The background job as what it reports, the requests it was started with and its stops. */
    private class FakeBackfillRunner : HealthConnectBackfillRunner {
        val run = MutableStateFlow<HealthConnectBackfillRun>(HealthConnectBackfillRun.None)
        val started = mutableListOf<HealthConnectBackfillRequest>()
        var cancels = 0

        /** What [start] and [cancel] throw, as a WorkManager that cannot be written to would. */
        var failure: Throwable? = null

        override fun observe(): Flow<HealthConnectBackfillRun> = run

        override suspend fun start(request: HealthConnectBackfillRequest) {
            failure?.let { throw it }
            started += request
        }

        override suspend fun cancel() {
            failure?.let { throw it }
            cancels++
        }
    }

    private fun record(
        id: String,
        startedAt: Long = clock - 3_600_000L,
    ) = HealthConnectRecord(
        id = id,
        session = HealthConnectSession(
            startedAt = startedAt,
            endedAt = startedAt + 1_800_000L,
            activity = WorkoutActivity.RUNNING,
        ),
        origin = "com.watch",
        writtenByThisApp = false,
    )

    private fun bodyRecord(
        id: String,
        metric: HealthConnectBodyMetric,
        value: Long,
        measuredAt: Long = clock - 3_600_000L,
    ) = HealthConnectBodyRecord(
        id = id,
        reading = HealthConnectBodyReading(metric = metric, measuredAt = measuredAt, value = value),
        writtenByThisApp = false,
    )

    /** The body history, keeping what the import handed it; [gate] holds a save open when set. */
    private class RecordingMeasurements : BodyMeasurementRepository {
        val inserted = mutableListOf<BodyMeasurement>()
        var batches = 0
        var gate: CompletableDeferred<Unit>? = null

        override fun getAll(): Flow<List<BodyMeasurement>> = flowOf(inserted.toList())

        override fun getLatest(): Flow<BodyMeasurement?> = flowOf(inserted.lastOrNull())

        override suspend fun get(id: Long): BodyMeasurement? = null

        override suspend fun getMeasuredBetween(
            measuredFrom: Long,
            measuredUntil: Long,
        ): List<BodyMeasurement> = inserted.toList()

        override suspend fun insert(measurement: BodyMeasurement): Long = error("the import inserts in one batch")

        override suspend fun getImportedRecords(measuredFrom: Long): List<HealthConnectImportedBodyRecord> = emptyList()

        /** How many entries [countToShare] answers, each with both figures, by the start it is asked from. */
        var toShare: (Long) -> Int = { 0 }

        override suspend fun countToShare(measuredFrom: Long): MeasurementsToShare =
            toShare(measuredFrom).let { MeasurementsToShare(withWeight = it, withBodyFat = it, withEither = it) }

        override suspend fun getToShare(
            measuredFrom: Long,
            withWeight: Boolean,
            withBodyFat: Boolean,
            beforeMeasuredAt: Long,
            beforeId: Long,
            limit: Int,
        ): List<BodyMeasurement> = error("the screen never shares the past itself")

        override suspend fun saveHealthConnectImport(
            added: List<BodyMeasurement>,
            completed: List<BodyMeasurement>,
            records: List<HealthConnectBodyRecord>,
            forgetBefore: Long,
        ) {
            batches++
            gate?.await()
            inserted += added
        }

        override suspend fun update(measurement: BodyMeasurement) = error("the import never edits")

        override suspend fun delete(id: Long) = error("the import never deletes")
    }

    /** The local side, keeping what it was handed; [gate] holds an insert open when set. */
    private class RecordingSessions : HealthConnectSessionRepository {
        val inserted = mutableListOf<WorkoutSession>()
        var batches = 0
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun getFinished(sessionId: Long): FinishedSessionActivity? = null

        override suspend fun getPerformedSets(sessionId: Long): List<PerformedSet> = emptyList()

        override suspend fun getCardioSets(sessionId: Long): List<WorkoutSet> = emptyList()

        override suspend fun getFinishedStartedBetween(
            startedFrom: Long,
            startedUntil: Long,
        ): List<WorkoutSession> = inserted.toList()

        override suspend fun getDeletedImportIds(
            startedFrom: Long,
            startedUntil: Long,
        ): Set<String> = emptySet()

        /** What [countToShare] answers, by the start it is asked from. */
        var toShare: (Long) -> SessionsToShare = { SessionsToShare(logged = 0, fromFiles = 0) }

        /** Every start [countToShare] was asked from, in order. */
        val countReads = mutableListOf<Long>()

        override suspend fun countToShare(startedFrom: Long): SessionsToShare {
            countReads += startedFrom
            return toShare(startedFrom)
        }

        override suspend fun getToShare(
            startedFrom: Long,
            includeFromFiles: Boolean,
            beforeStartedAt: Long,
            beforeId: Long,
            limit: Int,
        ): List<WorkoutSession> = error("the screen never shares the past itself")

        override suspend fun insertImported(sessions: List<WorkoutSession>): Int {
            batches++
            gate?.await()
            inserted += sessions
            return sessions.size
        }

        override suspend fun storeMeasuredCalories(
            sessionId: Long,
            kilocalories: Int,
        ): Boolean = error("the screen's import stores calories with the sessions it inserts")

        override suspend fun storeHeartRate(
            sessionId: Long,
            heartRate: SessionHeartRate,
        ): Boolean = error("the screen's import stores the heart rate with the sessions it inserts")
    }
}

/** Both calories permissions: sharing a workout's figure, and reading other apps' back. */
private val CALORIES = setOf(
    HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED,
    HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
)

private class FakeSetsConsent(var given: Boolean = false) : HealthConnectSetsConsent {

    override suspend fun isGiven(): Boolean = given

    override suspend fun set(given: Boolean) {
        this.given = given
    }
}
