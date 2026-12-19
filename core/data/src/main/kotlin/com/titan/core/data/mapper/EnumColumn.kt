package com.titan.core.data.mapper

/** [name] as a member of [T], or null when it is absent or unknown to this build. */
internal inline fun <reified T : Enum<T>> decodeEnum(name: String?): T? =
    if (name == null) {
        null
    } else {
        try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
