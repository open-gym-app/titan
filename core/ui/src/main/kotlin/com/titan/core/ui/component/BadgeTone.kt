package com.titan.core.ui.component

/** What a badge is for, which decides what it costs. */
enum class BadgeTone {

    /** A personal record, a live timer, a streak still running: look here first. */
    ACCENT,

    /** A neutral fact: a set type, a "soon". */
    NEUTRAL,

    /** Something lost or overdue. */
    CRITICAL,
}
