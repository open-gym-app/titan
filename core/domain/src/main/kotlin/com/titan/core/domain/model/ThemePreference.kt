package com.titan.core.domain.model

/** Which colour scheme the app renders in. */
enum class ThemePreference {

    LIGHT,

    DARK,

    /** Follow the device's own light/dark setting, whatever it is at render time. */
    SYSTEM,
}
