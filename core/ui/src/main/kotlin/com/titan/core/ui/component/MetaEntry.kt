package com.titan.core.ui.component

import androidx.compose.runtime.Immutable

/**
 * One fact: an eyebrow and the word under it.
 *
 * @param value already resolved to what the user reads.
 */
@Immutable
data class MetaEntry(
    val label: String,
    val value: String,
)
