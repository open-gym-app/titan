package com.titan.core.ui.chart

import androidx.compose.runtime.Immutable

/**
 * One label under a chart, and how much of the width it stands over.
 *
 * @property text what is drawn, or empty for a run the axis is skipping.
 * @property weight how many marks the run covers.
 */
@Immutable
data class ChartAxisLabel(
    val text: String,
    val weight: Float,
)
