package com.titan.feature.settings.component

/** One option in a [ChoiceDialog]: what it is called, what it means, and the value it stands for. */
data class SettingsChoice<T>(
    val value: T,
    val label: String,
    val detail: String? = null,
)
