package com.titan.core.ui.component

import java.text.BreakIterator
import java.util.Locale

/** The opening letter of a name, uppercased. */
internal fun String.initialGrapheme(): String {
    val trimmed = trim()
    if (trimmed.isEmpty()) return NO_INITIAL

    val graphemes = BreakIterator.getCharacterInstance(Locale.getDefault())
    graphemes.setText(trimmed)
    return trimmed.substring(0, graphemes.next()).uppercase(Locale.getDefault())
}

/** Shown for a name that is empty or all whitespace. */
private const val NO_INITIAL = "?"
