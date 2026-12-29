package com.titan.feature.settings.healthconnect

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.domain.healthconnect.HealthConnectBackfillRunner
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.availabilityOrUnsupported
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.BackfillHealthConnectUseCase
import com.titan.core.domain.usecase.ImportBodyFromHealthConnectUseCase
import com.titan.core.domain.usecase.ImportFromHealthConnectUseCase
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.IOException
import javax.inject.Inject

/** The Health Connect screen: what is granted, the requests for more, the imports and the sharing of past data. */
@HiltViewModel
class HealthConnectViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val healthConnect: HealthConnect,
    private val importFromHealthConnect: ImportFromHealthConnectUseCase,
    private val importBodyFromHealthConnect: ImportBodyFromHealthConnectUseCase,
    private val backfill: BackfillHealthConnectUseCase,
    private val backfillRunner: HealthConnectBackfillRunner,
    private val setsConsent: HealthConnectSetsConsent,
    private val clock: Clock,
) : ViewModel() {

    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    private val state = MutableStateFlow(
        HealthConnectUiState(
            availability = healthConnect.availabilityOrUnsupported(),
            permissions = healthConnect.permissions,
            rationaleOpen = screenState.value.rationaleOpen,
            refused = screenState.value.refused,
            bodyRefused = screenState.value.bodyRefused,
            caloriesRefused = screenState.value.caloriesRefused,
            setFiguresRefused = screenState.value.setFiguresRefused,
            heartRateRefused = screenState.value.heartRateRefused,
            canDisconnect = healthConnect.canRevokeAccess,
            setsDialogOpen = screenState.value.setsDialogOpen,
        ),
    )

    val uiState: StateFlow<HealthConnectUiState> = state.asStateFlow()

    /** When the dialog's counts were taken. */
    private var countedAt = 0L

    private var countJob: Job? = null

    private var importJob: Job? = null

    private var bodyImportJob: Job? = null

    /** Messages waiting behind [HealthConnectUiState.message]. */
    private val pendingMessages = ArrayDeque<HealthConnectMessage>()

    /** The last [HealthConnectUiState.messageId] given out. */
    private var lastMessageId = 0L

    /** The grant read in flight. */
    private var recheckJob: Job? = null

    /**
     * Whether the dialog that last answered was asked for the body figures by a screen already connected without them.
     */
    private var awaitingBodyAnswer = false

    /** [awaitingBodyAnswer], for a dialog asked while connected without writing or reading the calories. */
    private var awaitingCaloriesAnswer = false

    /** [awaitingBodyAnswer], for a dialog asked while connected without writing a cardio set's figures. */
    private var awaitingSetFiguresAnswer = false

    /** [awaitingBodyAnswer], for a dialog asked while connected without reading the heart rate. */
    private var awaitingHeartRateAnswer = false

    /** Whether the last grant read came back from the provider, and came back empty. */
    private var grantReadEmpty = false

    /**
     * Whether the consent has been written since this screen opened. The first read of it can land after a write, and
     * must not draw the choice the write replaced.
     */
    private var setsConsentWritten = false

    init {
        viewModelScope.launch {
            val given = setsConsent.isGiven()
            if (!setsConsentWritten) state.update { it.copy(setsShared = given) }
        }
        screenState.value.backfillDialog?.let { saved ->
            openBackfillDialog(HealthConnectBackfillDialog(saved.range, saved.includeFileImports))
        }
        viewModelScope.launch {
            backfillRunner.observe().collect { run ->
                state.update { it.copy(backfill = run) }
                if (run is HealthConnectBackfillRun.Running && state.value.backfillDialog != null) {
                    closeBackfillDialog()
                }
            }
        }
    }

    fun onEvent(event: HealthConnectEvent) {
        when (event) {
            HealthConnectEvent.Resumed -> recheck()

            HealthConnectEvent.ConnectRequested -> setRationaleOpen(true)

            HealthConnectEvent.RationaleDismissed -> setRationaleOpen(false)

            HealthConnectEvent.RationaleAccepted -> {
                screenState.update { it.copy(rationaleOpen = false, connectAgreesToSets = grantReadEmpty) }
                state.update { it.copy(rationaleOpen = false, permissionRequest = true) }
            }

            HealthConnectEvent.PermissionRequestLaunched -> state.update { it.copy(permissionRequest = false) }

            HealthConnectEvent.PermissionRequestFailed -> {
                state.update { it.copy(permissionRequest = false) }
                post(HealthConnectMessage.RequestFailed)
            }

            is HealthConnectEvent.PermissionResult -> onPermissionResult(event.granted)

            HealthConnectEvent.SetSharingRequested -> setSetsDialogOpen(true)

            HealthConnectEvent.SetSharingAccepted -> {
                setSetsDialogOpen(false)
                shareSets(true)
            }

            HealthConnectEvent.SetSharingDismissed -> setSetsDialogOpen(false)

            HealthConnectEvent.SetSharingStopped -> shareSets(false)

            HealthConnectEvent.WorkoutsImportRequested -> import()

            HealthConnectEvent.BodyImportRequested -> importBody()

            HealthConnectEvent.BackfillRequested -> requestBackfill()

            is HealthConnectEvent.BackfillRangeSelected -> updateBackfillDialog { it.copy(range = event.range) }

            is HealthConnectEvent.BackfillFileImportsToggled ->
                updateBackfillDialog { it.copy(includeFileImports = event.include) }

            HealthConnectEvent.BackfillConfirmed -> confirmBackfill()

            HealthConnectEvent.BackfillDismissed -> closeBackfillDialog()

            HealthConnectEvent.BackfillStopRequested -> stopBackfill()

            HealthConnectEvent.DisconnectRequested -> disconnect()

            HealthConnectEvent.MessageShown -> show(pendingMessages.removeFirstOrNull())
        }
    }

    /** What the system dialog answered. */
    private fun onPermissionResult(granted: Set<String>) {
        if (state.value.lacksBodyAccess) awaitingBodyAnswer = true
        if (state.value.lacksCaloriesAccess) awaitingCaloriesAnswer = true
        if (state.value.lacksSetFigureAccess) awaitingSetFiguresAnswer = true
        if (state.value.lacksHeartRateAccess) awaitingHeartRateAnswer = true
        val refused = granted.isEmpty()
        if (screenState.value.connectAgreesToSets && !refused) shareSets(true)
        screenState.update { it.copy(refused = refused, connectAgreesToSets = false) }
        state.update { it.copy(refused = refused) }
        recheck()
    }

    private fun recheck() {
        recheckJob?.cancel()
        val availability = healthConnect.availabilityOrUnsupported()
        val setsSupported = runCatching { healthConnect.supportsSets() }.getOrDefault(false)
        state.update { it.copy(availability = availability, setsSupported = setsSupported) }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            awaitingBodyAnswer = false
            awaitingCaloriesAnswer = false
            awaitingSetFiguresAnswer = false
            awaitingHeartRateAnswer = false
            grantReadEmpty = false
            state.update { it.copy(granted = emptySet()) }
            closeSetsDialogIfUndrawable()
            return
        }
        recheckJob = viewModelScope.launch {
            val read = try {
                healthConnect.grantedAccess()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                null
            }
            grantReadEmpty = read?.isEmpty() == true
            val granted = read.orEmpty()
            val judgesBodyAnswer = awaitingBodyAnswer
            val judgesCaloriesAnswer = awaitingCaloriesAnswer
            val judgesSetFiguresAnswer = awaitingSetFiguresAnswer
            val judgesHeartRateAnswer = awaitingHeartRateAnswer
            awaitingBodyAnswer = false
            awaitingCaloriesAnswer = false
            awaitingSetFiguresAnswer = false
            awaitingHeartRateAnswer = false
            state.update { current ->
                val next = current.copy(granted = granted, refused = current.refused && granted.isEmpty())
                next.copy(
                    bodyRefused = (current.bodyRefused || judgesBodyAnswer) && next.lacksBodyAccess,
                    caloriesRefused = (current.caloriesRefused || judgesCaloriesAnswer) && next.lacksCaloriesAccess,
                    setFiguresRefused =
                    (current.setFiguresRefused || judgesSetFiguresAnswer) && next.lacksSetFigureAccess,
                    heartRateRefused = (current.heartRateRefused || judgesHeartRateAnswer) && next.lacksHeartRateAccess,
                )
            }
            val bodyRefused = state.value.bodyRefused
            val caloriesRefused = state.value.caloriesRefused
            val setFiguresRefused = state.value.setFiguresRefused
            val heartRateRefused = state.value.heartRateRefused
            screenState.update {
                it.copy(
                    refused = it.refused && granted.isEmpty(),
                    bodyRefused = bodyRefused,
                    caloriesRefused = caloriesRefused,
                    setFiguresRefused = setFiguresRefused,
                    heartRateRefused = heartRateRefused,
                )
            }
            closeSetsDialogIfUndrawable()
        }
    }

    /**
     * Closes the sets dialog where the screen would not draw it: without the exercise write, or where Health Connect
     * stores no sets.
     */
    private fun closeSetsDialogIfUndrawable() {
        val current = state.value
        if (current.setsDialogOpen && !(current.canWriteExercise && current.setsSupported)) {
            setSetsDialogOpen(false)
        }
    }

    /** Runs the workout import, one at a time. */
    private fun import() {
        if (importJob?.isActive == true || !state.value.canReadExercise) return
        state.update { it.copy(isImporting = true) }
        importJob = viewModelScope.launch {
            val result = importFromHealthConnect()
            val message = result.fold(
                onSuccess = { HealthConnectMessage.Imported(it.imported) },
                onFailure = { HealthConnectMessage.ImportFailed },
            )
            state.update { it.copy(isImporting = false) }
            post(message)
            val failure = result.exceptionOrNull()
            if (failure is HealthConnectError || failure is SecurityException) recheck()
        }
    }

    /** Runs the body import, one at a time. */
    private fun importBody() {
        if (bodyImportJob?.isActive == true || !state.value.canReadBody) return
        state.update { it.copy(isImportingBody = true) }
        bodyImportJob = viewModelScope.launch {
            val result = importBodyFromHealthConnect()
            val message = result.fold(
                onSuccess = { HealthConnectMessage.ImportedMeasurements(it.imported) },
                onFailure = { HealthConnectMessage.ImportFailed },
            )
            state.update { it.copy(isImportingBody = false) }
            post(message)
            val failure = result.exceptionOrNull()
            if (failure is HealthConnectError || failure is SecurityException) recheck()
        }
    }

    /** Opens the dialog before sharing past data. */
    private fun requestBackfill() {
        val current = state.value
        if (current.backfill is HealthConnectBackfillRun.Running || !current.canShareHistory) return
        if (current.backfillDialog != null) return
        openBackfillDialog(HealthConnectBackfillDialog())
    }

    /** Shows [dialog] and counts what every range holds. */
    private fun openBackfillDialog(dialog: HealthConnectBackfillDialog) {
        setBackfillDialog(dialog)
        countJob?.cancel()
        countJob = viewModelScope.launch {
            val now = clock.nowMillis()
            val counts = try {
                HealthConnectBackfillRange.entries.associateWith { backfill.count(it.startedFrom(now)) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                null
            }
            if (counts == null) {
                closeBackfillDialog()
                post(HealthConnectMessage.BackfillCountFailed)
                return@launch
            }
            countedAt = now
            state.update { current -> current.copy(backfillDialog = current.backfillDialog?.copy(counts = counts)) }
        }
    }

    /**
     * Starts the run the dialog describes, if it describes anything: a confirm before the counts are in, or over a
     * range with nothing to send, is a stray tap on a button that is not offered.
     */
    private fun confirmBackfill() {
        val current = state.value
        val dialog = current.backfillDialog ?: return
        if (dialog.selectedTotal(current::shareable) == 0) return
        val request = HealthConnectBackfillRequest(
            startedFrom = dialog.range.startedFrom(countedAt),
            includeFileImports = dialog.includeFileImports,
        )
        closeBackfillDialog()
        viewModelScope.launch {
            runCatching { backfillRunner.start(request) }.onFailure { failure ->
                if (failure is CancellationException) throw failure
                post(HealthConnectMessage.BackfillStartFailed)
            }
        }
    }

    /** Stops the run. */
    private fun stopBackfill() {
        viewModelScope.launch {
            runCatching { backfillRunner.cancel() }.onFailure { if (it is CancellationException) throw it }
        }
    }

    private fun updateBackfillDialog(change: (HealthConnectBackfillDialog) -> HealthConnectBackfillDialog) {
        val dialog = state.value.backfillDialog ?: return
        setBackfillDialog(change(dialog))
    }

    private fun closeBackfillDialog() {
        countJob?.cancel()
        setBackfillDialog(null)
    }

    private fun setBackfillDialog(dialog: HealthConnectBackfillDialog?) {
        screenState.update {
            it.copy(backfillDialog = dialog?.let { open -> SavedBackfillDialog(open.range, open.includeFileImports) })
        }
        state.update { it.copy(backfillDialog = dialog) }
    }

    /** Takes the grant back, where the app can. */
    private fun disconnect() {
        if (!state.value.canDisconnect) return
        viewModelScope.launch {
            val failed = try {
                healthConnect.revokeAccess()
                false
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                true
            }
            if (failed) post(HealthConnectMessage.DisconnectFailed)
            recheck()
        }
    }

    /** Shows [message] now if nothing is waiting to be shown, or queues it behind what is. */
    private fun post(message: HealthConnectMessage) {
        val current = state.value.message
        when {
            current == null -> show(message)
            current != message && message !in pendingMessages -> pendingMessages.addLast(message)
        }
    }

    /** Puts [message] in the slot under a new id, or empties the slot when it is null. */
    private fun show(message: HealthConnectMessage?) {
        if (message == null) {
            state.update { it.copy(message = null) }
        } else {
            lastMessageId += 1
            val id = lastMessageId
            state.update { it.copy(message = message, messageId = id) }
        }
    }

    private fun shareSets(share: Boolean) {
        viewModelScope.launch {
            try {
                setsConsent.set(share)
                setsConsentWritten = true
                state.update { it.copy(setsShared = share) }
            } catch (_: IOException) {
                post(HealthConnectMessage.SetSharingFailed)
            }
        }
    }

    private fun setSetsDialogOpen(open: Boolean) {
        screenState.update { it.copy(setsDialogOpen = open) }
        state.update { it.copy(setsDialogOpen = open) }
    }

    private fun setRationaleOpen(open: Boolean) {
        screenState.update { it.copy(rationaleOpen = open) }
        state.update { it.copy(rationaleOpen = open) }
    }

    /** What survives a process death. */
    @Serializable
    private data class ScreenState(
        val rationaleOpen: Boolean = false,
        val refused: Boolean = false,
        val bodyRefused: Boolean = false,
        val caloriesRefused: Boolean = false,
        val setFiguresRefused: Boolean = false,
        val heartRateRefused: Boolean = false,
        val setsDialogOpen: Boolean = false,
        val connectAgreesToSets: Boolean = false,
        val backfillDialog: SavedBackfillDialog? = null,
    )

    /** The part of [HealthConnectBackfillDialog] the user chose; its counts are taken again. */
    @Serializable
    private data class SavedBackfillDialog(
        val range: HealthConnectBackfillRange,
        val includeFileImports: Boolean,
    )
}
