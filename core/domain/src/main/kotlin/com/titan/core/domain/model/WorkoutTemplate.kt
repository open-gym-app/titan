package com.titan.core.domain.model

/** A saved exercise sequence. */
data class WorkoutTemplate(
    val id: Long = 0,
    val name: String,
    val category: TemplateCategory? = null,
    val icon: String? = null,
)
