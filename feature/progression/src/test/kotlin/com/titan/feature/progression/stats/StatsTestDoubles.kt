package com.titan.feature.progression.stats

import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.MuscleTraining
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Midday on [date] in the device's zone — the zone the screen derives "today" in. */
fun middayOn(date: LocalDate): Long =
    date.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** One muscle group's training over the window. */
fun trained(
    id: Long,
    name: String,
    sets: Int,
    isPrimary: Boolean = true,
) = MuscleTraining(
    muscle = MuscleGroup(id = id, name = name),
    sets = sets,
    volume = sets * 1_000_000L,
    isPrimary = isPrimary,
)
