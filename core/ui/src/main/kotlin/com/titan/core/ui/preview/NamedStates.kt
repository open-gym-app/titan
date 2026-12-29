package com.titan.core.ui.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider

/** The states one preview draws, each with the name its screenshot takes. */
abstract class NamedStates<T>(private vararg val states: Pair<String, T>) : PreviewParameterProvider<T> {

    override val values: Sequence<T> = states.asSequence().map { (_, state) -> state }

    override fun getDisplayName(index: Int): String = states[index].first
}
