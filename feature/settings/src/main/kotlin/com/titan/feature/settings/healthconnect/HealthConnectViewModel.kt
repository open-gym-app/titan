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

/**
 * The Health Connect screen: what is granted, the conversation that grants it — including, for a
 * user already connected, the calories (shared or read), a cardio set's distance, elevation and
 * steps, the heart rate and the body figures they have not been asked for — the two imports,
 * workouts and weight and body fat, and the sharing of what was logged before connecting.
 *
 * ### The rationale comes first, every time
 *
 * "Connect" opens an explanation of what will be read and written, and only its "Continue"
 * launches the system dialog. Health Connect lists permissions by name and nothing else; a user
 * who has not been told that Titan writes a workout's sets with their reps and weights, its
 * calories as total rather than active, that a watch's calories replace its estimate, that a
 * watch's heart rate is read and never written, or a weight and not a waist, is being asked to
 * grant something they cannot judge — and Health Connect stops showing its dialog after the second
 * refusal, so an unexplained first ask is one of only two chances. The body row, the calories rows,
 * the distance, elevation and steps rows and the heart rate row, which ask a user already
 * connected for what they have not granted, go through the same explanation.
 *
 * ### Sets need a yes of their own
 *
 * Sets travel under the exercise write, which a user may have granted when Titan promised not to
 * send them, so no permission can stand for agreeing to it ([HealthConnectSetsConsent]).
 * Connecting through the rationale agrees; anyone already connected is asked on
 * the sets' row, in a dialog about nothing else, and can stop there.
 *
 * ### Nothing is cached
 *
 * The grant is read on every resume. It changes in Health Connect's own settings, which this
 * screen links to, and the user comes back from there to a screen that has to say what is true
 * now. See [HealthConnect] for why there is no preference to read instead.
 *
 * ### Past workouts go only when asked, and after a count
 *
 * Sharing what was logged before connecting starts from its own row, never from a grant: see
 * [HealthConnectBackfillRunner]. Its dialog counts what each range holds before it offers "Share",
 * so nobody sends a thousand workouts thinking they were sending a month's. The run itself belongs
 * to the runner, not to this ViewModel — it outlives the screen — so the screen only observes it,
 * starts it and stops it.
 */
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

    /**
     * When the dialog's counts were taken. A run starts from the same instant, so the range the
     * user confirms covers what they were shown rather than a window that moved while they read.
     */
    private var countedAt = 0L

    private var countJob: Job? = null

    private var importJob: Job? = null

    private var bodyImportJob: Job? = null

    /**
     * Messages waiting behind [HealthConnectUiState.message]. The two imports run side by side
     * and the screen only collects while it is started, so both can finish while the user is in
     * Health Connect's settings; one slot would keep only the last of them.
     */
    private val pendingMessages = ArrayDeque<HealthConnectMessage>()

    /** The last [HealthConnectUiState.messageId] given out. */
    private var lastMessageId = 0L

    /**
     * The grant read in flight. One at a time, the newest winning: a resume, a dialog's answer
     * and a disconnect can each ask within the same moment, and an older answer landing last
     * would draw a grant that is no longer true.
     */
    private var recheckJob: Job? = null

    /**
     * Whether the dialog that last answered was asked for the body figures by a screen already
     * connected without them. A field rather than an argument to [recheck]: the resume that
     * follows the dialog starts a read of its own, which cancels the one the answer started, and
     * whichever read lands has to judge the answer.
     */
    private var awaitingBodyAnswer = false

    /** [awaitingBodyAnswer], for a dialog asked while connected without writing or reading the calories. */
    private var awaitingCaloriesAnswer = false

    /** [awaitingBodyAnswer], for a dialog asked while connected without writing a cardio set's figures. */
    private var awaitingSetFiguresAnswer = false

    /** [awaitingBodyAnswer], for a dialog asked while connected without reading the heart rate. */
    private var awaitingHeartRateAnswer = false

    /**
     * Whether the last grant read came back from the provider, and came back empty. Not the same
     * as [HealthConnectUiState.granted] being empty: a read that fails, or a provider that is not
     * there, is drawn as nothing granted too, and neither says the user is not connected.
     */
    private var grantReadEmpty = false

    /**
     * Whether the consent has been written since this screen opened. The first read of it can
     * land after a write, and must not draw the choice the write replaced.
     */
    private var setsConsentWritten = false

    init {
        viewModelScope.launch {
            val given = setsConsent.isGiven()
            if (!setsConsentWritten) state.update { it.copy(setsShared = given) }
        }
        // A dialog that was open when the process died comes back with the choice the user had
        // made, counted again: the counts are not saved, and would be stale if they were.
        screenState.value.backfillDialog?.let { saved ->
            openBackfillDialog(HealthConnectBackfillDialog(saved.range, saved.includeFileImports))
        }
        viewModelScope.launch {
            backfillRunner.observe().collect { run ->
                state.update { it.copy(backfill = run) }
                // A dialog restored while a run is going would offer a "Share" the runner ignores,
                // since it keeps the run already going: the row offers "Stop" instead.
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
                // The rationale says the sets are shared, so for someone connecting, the grant that
                // follows agrees to it. Someone already connected is asked on the sets' own row: they
                // opened this to grant something else. Only a grant read back as empty says which:
                // a rationale restored after the process died can be continued before the first
                // read lands, and a read that failed is drawn as empty, and neither must agree for
                // someone already connected. The agreement waits for the dialog's answer, because
                // "Continue" is not connecting: a user who then refuses, or backs out, has agreed
                // to nothing.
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

    /**
     * What the system dialog answered.
     *
     * Read back from Health Connect rather than taken from [granted]: the dialog reports what it
     * granted *this time*, and a user who had allowed writing before and now allowed reading has
     * both. A request that came back empty is remembered as a refusal, so the screen can point at
     * Health Connect's settings beside a dialog that may no longer appear — beside, not instead,
     * because backing out of the dialog comes back empty too, and the dialog will still show. A
     * request made from the body group is judged by the grant read back: it was refused if neither
     * body figure is in it. One made while connected without writing or reading the calories is
     * judged the same way, by whether both are in it now — the dialog asks for everything at once,
     * so a user who lacked several can allow one and refuse another, and the row still missing its
     * permission points at Health Connect's settings while the other says it is on. One made while
     * connected without writing one of a cardio set's figures is judged the same way, by whether all
     * three are in it now. One made while connected without the heart rate is judged by whether it
     * is in the grant now.
     */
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
        // Asked again with the rest: an update to Health Connect can bring the support in. A check
        // that throws reads as no support, as the availability's does.
        val setsSupported = runCatching { healthConnect.supportsSets() }.getOrDefault(false)
        state.update { it.copy(availability = availability, setsSupported = setsSupported) }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            // Nothing is granted with no provider, so the answer the dialog gave has nothing left
            // to be judged against — and kept, a resume once Health Connect is back would judge
            // it then, and call a request nobody made since a refusal.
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
            // A provider that will not answer is drawn as nothing granted: every control behind a
            // grant would fail the same way, and "Connect" is the one that can fix it.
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
                // A grant clears an earlier refusal — the user went to Health Connect's settings
                // and allowed it there.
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
     * Closes the sets dialog where the screen would not draw it: without the exercise write, or
     * where Health Connect stores no sets. Left open, it would come back unasked the moment both
     * returned, long after the user stopped looking at it.
     */
    private fun closeSetsDialogIfUndrawable() {
        val current = state.value
        if (current.setsDialogOpen && !(current.canWriteExercise && current.setsSupported)) {
            setSetsDialogOpen(false)
        }
    }

    /**
     * Runs the workout import, one at a time.
     *
     * A double tap would otherwise start two that read the same month and race to store it. The
     * unique index would keep the history right, but the first one's count would be followed by a
     * "nothing new" that reads as if it took the count back.
     */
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
            // A refusal means the grant or the provider changed under the screen — read access
            // taken back in Health Connect's settings, or the app uninstalled — so what it draws
            // is read again rather than left offering an import that will fail the same way. The
            // provider's own `SecurityException` is the same refusal arriving after the check
            // rather than before it, as `HealthConnectSyncWorker` reads it too.
            val failure = result.exceptionOrNull()
            if (failure is HealthConnectError || failure is SecurityException) recheck()
        }
    }

    /**
     * Runs the body import, one at a time, for [import]'s reasons — and more so here: nothing
     * unique in the table holds a weigh-in once, so two imports racing each other would both read
     * it as new before either stored it, and store it twice. Separate from the workout import,
     * which can run beside it.
     */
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
            // Read again on a refusal, the provider's own included, for [import]'s reason.
            val failure = result.exceptionOrNull()
            if (failure is HealthConnectError || failure is SecurityException) recheck()
        }
    }

    /**
     * Opens the dialog before sharing past data. Not while a run is going — the row offers "Stop"
     * instead — nor with nothing writable granted, where the row says what to allow.
     */
    private fun requestBackfill() {
        val current = state.value
        if (current.backfill is HealthConnectBackfillRun.Running || !current.canShareHistory) return
        if (current.backfillDialog != null) return
        openBackfillDialog(HealthConnectBackfillDialog())
    }

    /**
     * Shows [dialog] and counts what every range holds — three counts, so the user can compare
     * them without a wait between each pick. A count that fails closes the dialog and says so: a
     * "Share" with no number beside it is the blind send the dialog is there to prevent.
     */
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
     * Starts the run the dialog describes, if it describes anything: a confirm before the counts
     * are in, or over a range with nothing to send, is a stray tap on a button that is not offered.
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
            // Broad, as the import screen's start is: enqueueing is a platform call whose failures
            // this build cannot enumerate, and every one means the same to the user — nothing was
            // started, and nothing was sent.
            runCatching { backfillRunner.start(request) }.onFailure { failure ->
                if (failure is CancellationException) throw failure
                post(HealthConnectMessage.BackfillStartFailed)
            }
        }
    }

    /**
     * Stops the run. A cancel that cannot reach WorkManager leaves the run going, which the row
     * still shows with its "Stop", so it is not worth a sentence of its own.
     */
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

    /**
     * Takes the grant back, where the app can. From Android 14 the screen sends the user to
     * Health Connect's permission page instead and this is never asked; the guard keeps a stray
     * event from reporting a failure for a button that was not there.
     */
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

    /**
     * Shows [message] now if nothing is waiting to be shown, or queues it behind what is.
     *
     * A message equal to one already waiting is dropped: the same sentence twice in a row says
     * nothing the first did not.
     */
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

    /**
     * What survives a process death: whether the rationale was up, and whether the last request
     * was refused — the first one, or one asked for the body figures, the calories, a cardio set's
     * figures or the heart rate — whether the sets dialog was up, whether the request in flight
     * connects someone and so agrees to sharing sets once it is answered with a grant, and the
     * sharing dialog's choice, if it was open. Not the one-shot —
     * re-launching the system dialog unasked on the way back in is what the notification prompt is
     * careful never to do either — and not the grant, which is read again on the resume that
     * follows a restore.
     */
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
