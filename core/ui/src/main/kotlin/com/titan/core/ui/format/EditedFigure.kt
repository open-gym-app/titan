package com.titan.core.ui.format

/**
 * The figure a field that showed [stored] says now: [stored] itself while [text] still reads as [show] writes it, and
 * what [parse] makes of [text] otherwise.
 *
 * Proof: `figures/untouched-figure-is-kept`.
 */
inline fun <T : Any> editedFigure(
    text: String,
    stored: T?,
    show: (T) -> String,
    parse: (String) -> T?,
): T? = stored?.takeIf { text.trim() == show(it).trim() } ?: parse(text)
