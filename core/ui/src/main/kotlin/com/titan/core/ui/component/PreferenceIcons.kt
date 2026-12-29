package com.titan.core.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem

/** What a training goal looks like: a barbell, a bolt, a runner, a slider. */
fun TrainingGoal.icon(): ImageVector =
    when (this) {
        TrainingGoal.STRENGTH -> Icons.Outlined.FitnessCenter
        TrainingGoal.HYPERTROPHY -> Icons.Outlined.Bolt
        TrainingGoal.ENDURANCE -> Icons.AutoMirrored.Outlined.DirectionsRun
        TrainingGoal.CUSTOM -> Icons.Outlined.Tune
    }

/** What a fitness level looks like: a seedling, a staircase, a ribbon. */
fun FitnessLevel.icon(): ImageVector =
    when (this) {
        FitnessLevel.BEGINNER -> Icons.Outlined.Eco
        FitnessLevel.INTERMEDIATE -> Icons.Outlined.Stairs
        FitnessLevel.ADVANCED -> Icons.Outlined.WorkspacePremium
    }

/** What a unit system looks like: a balance for kilograms, a ruler for pounds and miles. */
fun UnitSystem.icon(): ImageVector =
    when (this) {
        UnitSystem.METRIC -> Icons.Outlined.Scale
        UnitSystem.IMPERIAL -> Icons.Outlined.Straighten
    }
