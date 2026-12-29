package com.titan.feature.session

import com.titan.core.domain.model.SessionProgression
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/** Carries what a finish earned from the workout screen to the recap that celebrates it. */
@Singleton
class SessionProgressionHandoff @Inject constructor() {

    private val slot = AtomicReference<SessionProgression?>(null)

    /** Leaves [progression] for the recap of the session it describes. */
    fun offer(progression: SessionProgression) {
        slot.set(progression)
    }

    /** Takes the progression for [sessionId], or null if there is none for it. */
    fun take(sessionId: Long): SessionProgression? {
        val held = slot.get() ?: return null
        if (held.sessionId != sessionId) return null
        return if (slot.compareAndSet(held, null)) held else null
    }
}
