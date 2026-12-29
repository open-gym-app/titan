package com.titan.feature.onboarding

import androidx.lifecycle.SavedStateHandle

/** The handle as the system hands it back after the process was killed. */
internal fun SavedStateHandle.afterProcessDeath(): SavedStateHandle =
    SavedStateHandle(keys().associateWith { get<Any?>(it) })
