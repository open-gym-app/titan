package com.titan.feature.progression.body

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.healthconnect.availabilityOrUnsupported
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.BodyMeasurementValidator
import com.titan.core.ui.format.localDateOf
import com.titan.core.ui.state.savedScreenState
import com.titan.feature.progression.stats.ProgressionTimeframe
import com.titan.feature.progression.stats.StatsTimeframe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** The body screen: what the user has measured, and the form that adds to it. */
@HiltViewModel
class BodyMeasurementsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timeframe: ProgressionTimeframe,
    private val repository: BodyMeasurementRepository,
    private val clock: Clock,
    private val healthConnect: HealthConnect,
    private val healthConnectSync: HealthConnectBodySyncScheduler,
) : ViewModel() {

    /** The entry being logged or corrected, or null when the sheet is closed. */
    private val form = savedStateHandle.savedScreenState(viewModelScope) { OpenForm() }

    /** Whether [save]'s write is still in flight. */
    private val saving = MutableStateFlow(false)

    /** The entry behind the undo offer. */
    private val deleted = MutableStateFlow<BodyMeasurement?>(null)

    /** See [BodyMeasurementsUiState.healthConnectAvailable]. */
    private val healthConnectAvailable = MutableStateFlow(isHealthConnectAvailable())

    init {
        timeframe.restoreThrough(savedStateHandle, viewModelScope)
    }

    val uiState: StateFlow<BodyMeasurementsUiState> = combine(
        combine(timeframe.selected, repository.getAll(), ::Pair),
        form,
        saving,
        deleted,
        healthConnectAvailable,
    ) { (selected, history), open, isSaving, offered, available ->
        BodyMeasurementsUiState(
            timeframe = selected,
            isLoading = false,
            history = history,
            window = history.inside(selected),
            form = open.entry,
            isSaving = isSaving,
            deleted = offered,
            healthConnectAvailable = available,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = BodyMeasurementsUiState(
            timeframe = timeframe.selected.value,
            form = form.value.entry,
            healthConnectAvailable = healthConnectAvailable.value,
        ),
    )

    fun onEvent(event: BodyMeasurementsEvent) {
        when (event) {
            is BodyMeasurementsEvent.TimeframeSelected -> timeframe.select(event.timeframe)
            BodyMeasurementsEvent.LogRequested -> form.value = OpenForm(prefilledEntry())
            is BodyMeasurementsEvent.EditRequested -> form.value = OpenForm(event.measurement)
            BodyMeasurementsEvent.FormDismissed -> form.value = OpenForm()
            is BodyMeasurementsEvent.Saved -> save(event.measurement)
            is BodyMeasurementsEvent.Deleted -> delete(event.id)
            BodyMeasurementsEvent.DeleteUndone -> undoDelete()
            BodyMeasurementsEvent.DeleteDismissed -> deleted.value = null
            BodyMeasurementsEvent.HealthConnectRechecked -> healthConnectAvailable.value = isHealthConnectAvailable()
        }
    }

    /** A new entry, dated now and carrying the last value of every figure. */
    private fun prefilledEntry(): BodyMeasurement {
        val readings = uiState.value.readings
        val now = clock.nowMillis()

        val blank = BodyMeasurement(
            id = NEW_ENTRY,
            weight = readings.weight,
            bodyFat = readings.bodyFat,
            notes = null,
            createdAt = now,
            updatedAt = now,
        )
        return BodySite.entries.fold(blank) { entry, site -> site.on(entry, readings[site]) }
    }

    /** Stores [measurement], or drops it when it breaks a rule or no form is open. */
    private fun save(measurement: BodyMeasurement) {
        if (!BodyMeasurementValidator.validate(measurement).isValid) return
        val open = form.value
        if (saving.value || open.entry == null) return

        val stamped = measurement.copy(updatedAt = clock.nowMillis())
        saving.value = true

        viewModelScope.launch {
            val id = writeReturning {
                if (stamped.id == NEW_ENTRY) repository.insert(stamped) else stamped.also { repository.update(it) }.id
            }

            saving.value = false
            if (id != null) {
                form.compareAndSet(open, OpenForm())
                requestHealthConnectSync(id, stamped.createdAt)
            }
        }
    }

    /** Removes the entry [id] names, and offers it back. */
    private fun delete(id: Long) {
        val entry = uiState.value.history.firstOrNull { it.id == id }
        viewModelScope.launch {
            if (write { repository.delete(id) } != null && entry != null) {
                deleted.value = entry
                requestHealthConnectSync(entry.id, entry.createdAt)
            }
        }
    }

    /** Puts the entry behind the undo offer back, under its own id and dates. */
    private fun undoDelete() {
        val entry = deleted.value ?: return
        deleted.value = null
        viewModelScope.launch {
            if (write { repository.insert(entry) } != null) requestHealthConnectSync(entry.id, entry.createdAt)
        }
    }

    /** Asks for [id]'s records in Health Connect to be brought in line with the store. */
    private fun requestHealthConnectSync(
        id: Long,
        measuredAt: Long,
    ) {
        runCatching { healthConnectSync.requestSync(id, measuredAt) }
    }

    /** Whether Health Connect can be used here, with a status check that throws read as no. */
    private fun isHealthConnectAvailable(): Boolean =
        healthConnect.availabilityOrUnsupported() == HealthConnectAvailability.AVAILABLE

    /**
     * Runs a store write, or reports that it failed.
     *
     * @return [Unit] when the write went through, or null when it did not.
     */
    private suspend fun write(block: suspend () -> Unit): Unit? = writeReturning(block)

    /** [write], handing back what [block] returned. */
    private suspend fun <T : Any> writeReturning(block: suspend () -> T): T? =
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            null
        }

    /** The entries [selected] covers, oldest first. */
    private fun List<BodyMeasurement>.inside(selected: StatsTimeframe): List<BodyMeasurement> {
        val days = selected.period(today(), firstMeasurementDay())
        return asReversed().filter { localDateOf(it.createdAt) in days }
    }

    /** The day the history opens on, for [StatsTimeframe.ALL], or null when there is none. */
    private fun List<BodyMeasurement>.firstMeasurementDay(): LocalDate? =
        lastOrNull()?.let { localDateOf(it.createdAt) }

    /** The day it is, in the zone the user is measuring themselves in. */
    private fun today(): LocalDate = localDateOf(clock.nowMillis())

    /** The open form, as one saveable value. */
    @Serializable
    private data class OpenForm(val entry: BodyMeasurement? = null)

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
