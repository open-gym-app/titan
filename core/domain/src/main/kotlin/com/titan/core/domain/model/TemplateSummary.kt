package com.titan.core.domain.model

import kotlin.time.Duration

/**
 * A saved template as a list row shows it: `Push Day · Upper — 8 ex · ~55m — STRENGTH`.
 *
 * @property exerciseCount how many exercises the template lays out, supersets counted as their members.
 * @property estimatedDuration the pacing figure from [com.titan.core.domain.template.TemplateDuration], accurate to
 *   about the nearest five minutes.
 */
data class TemplateSummary(
    val template: WorkoutTemplate,
    val exerciseCount: Int,
    val estimatedDuration: Duration,
)
