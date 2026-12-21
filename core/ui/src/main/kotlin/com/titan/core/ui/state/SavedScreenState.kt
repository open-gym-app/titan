package com.titan.core.ui.state

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** A ViewModel's own screen state, held in a [MutableStateFlow] that survives process death. */
private val screenStateJson = Json {
    ignoreUnknownKeys = true
    classDiscriminator = "type"
}

/** The key every screen state is saved under. */
const val SCREEN_STATE_KEY: String = "com.titan.screenState"

/**
 * A [MutableStateFlow] seeded from saved state, and written back to it as it changes.
 *
 * @param scope the ViewModel's own scope.
 * @param key see [SCREEN_STATE_KEY].
 * @param initial what the screen opens on when there is nothing saved.
 */
inline fun <reified T : Any> SavedStateHandle.savedScreenState(
    scope: CoroutineScope,
    key: String = SCREEN_STATE_KEY,
    noinline initial: () -> T,
): MutableStateFlow<T> = savedScreenState(scope, serializer(), key, initial)

/** [savedScreenState]'s body, with the serializer passed. */
@PublishedApi
internal fun <T : Any> SavedStateHandle.savedScreenState(
    scope: CoroutineScope,
    serializer: KSerializer<T>,
    key: String,
    initial: () -> T,
): MutableStateFlow<T> {
    val restored = (get<Any?>(key) as? String)?.let { saved ->
        try {
            screenStateJson.decodeFromString(serializer, saved)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    val state = MutableStateFlow(restored ?: initial())

    scope.launch {
        state.collect { value ->
            try {
                this@savedScreenState[key] = screenStateJson.encodeToString(serializer, value)
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    return state
}
