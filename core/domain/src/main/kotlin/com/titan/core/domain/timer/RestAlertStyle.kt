package com.titan.core.domain.timer

/** The three positions the device's ringer switch can be in. */
enum class RingerMode {

    /** The phone has been told to make no noise of any kind. */
    SILENT,

    /** No tone, but a buzz. */
    VIBRATE,

    /** Ordinary. */
    NORMAL,
}

/** What the end of a rest is allowed to do to a phone in a given [RingerMode]. */
data class RestAlertStyle(
    val tone: Boolean,
    val vibration: Boolean,
) {

    /** Whether this alert would be noticed at all. */
    val isAudible: Boolean get() = tone || vibration

    companion object {

        /** What a rest-over alert may do with the ringer in [mode]. */
        fun forRingerMode(mode: RingerMode): RestAlertStyle =
            when (mode) {
                RingerMode.SILENT -> RestAlertStyle(tone = false, vibration = false)
                RingerMode.VIBRATE -> RestAlertStyle(tone = false, vibration = true)
                RingerMode.NORMAL -> RestAlertStyle(tone = true, vibration = true)
            }
    }
}
