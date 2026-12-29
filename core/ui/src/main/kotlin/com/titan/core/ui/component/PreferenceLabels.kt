package com.titan.core.ui.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.ui.R

/** What a colour scheme is called: `Light`, `Dark`, `Auto`. */
@Composable
@ReadOnlyComposable
fun ThemePreference.label(): String = stringResource(labelRes())

@StringRes
internal fun ThemePreference.labelRes(): Int =
    when (this) {
        ThemePreference.LIGHT -> R.string.preference_theme_light
        ThemePreference.DARK -> R.string.preference_theme_dark
        ThemePreference.SYSTEM -> R.string.preference_theme_system
    }

/** What following the device means, or null for the two schemes that are what they say. */
@Composable
@ReadOnlyComposable
fun ThemePreference.detailOrNull(): String? =
    when (this) {
        ThemePreference.SYSTEM -> stringResource(R.string.preference_theme_system_detail)
        ThemePreference.LIGHT, ThemePreference.DARK -> null
    }

/** What a unit system is called: `Metric`, `Imperial`. */
@Composable
@ReadOnlyComposable
fun UnitSystem.label(): String = stringResource(labelRes())

@StringRes
internal fun UnitSystem.labelRes(): Int =
    when (this) {
        UnitSystem.METRIC -> R.string.preference_units_metric
        UnitSystem.IMPERIAL -> R.string.preference_units_imperial
    }

/** The units themselves — `Kilograms and kilometres`. */
@Composable
@ReadOnlyComposable
fun UnitSystem.detail(): String =
    stringResource(
        when (this) {
            UnitSystem.METRIC -> R.string.preference_units_metric_detail
            UnitSystem.IMPERIAL -> R.string.preference_units_imperial_detail
        },
    )

/** What a training goal is called: `Strength`, `Hypertrophy`, `Endurance`, `Custom`. */
@Composable
@ReadOnlyComposable
fun TrainingGoal.label(): String = stringResource(labelRes())

@StringRes
internal fun TrainingGoal.labelRes(): Int =
    when (this) {
        TrainingGoal.STRENGTH -> R.string.preference_goal_strength
        TrainingGoal.HYPERTROPHY -> R.string.preference_goal_hypertrophy
        TrainingGoal.ENDURANCE -> R.string.preference_goal_endurance
        TrainingGoal.CUSTOM -> R.string.preference_goal_custom
    }

/** What training for that goal looks like — `Heavy, low reps, long rests`. */
@Composable
@ReadOnlyComposable
fun TrainingGoal.detail(): String =
    stringResource(
        when (this) {
            TrainingGoal.STRENGTH -> R.string.preference_goal_strength_detail
            TrainingGoal.HYPERTROPHY -> R.string.preference_goal_hypertrophy_detail
            TrainingGoal.ENDURANCE -> R.string.preference_goal_endurance_detail
            TrainingGoal.CUSTOM -> R.string.preference_goal_custom_detail
        },
    )

/** What a fitness level is called: `Beginner`, `Intermediate`, `Advanced`. */
@Composable
@ReadOnlyComposable
fun FitnessLevel.label(): String = stringResource(labelRes())

@StringRes
internal fun FitnessLevel.labelRes(): Int =
    when (this) {
        FitnessLevel.BEGINNER -> R.string.preference_level_beginner
        FitnessLevel.INTERMEDIATE -> R.string.preference_level_intermediate
        FitnessLevel.ADVANCED -> R.string.preference_level_advanced
    }

/** How long somebody at that level has been training — `Under a year of training`. */
@Composable
@ReadOnlyComposable
fun FitnessLevel.detail(): String =
    stringResource(
        when (this) {
            FitnessLevel.BEGINNER -> R.string.preference_level_beginner_detail
            FitnessLevel.INTERMEDIATE -> R.string.preference_level_intermediate_detail
            FitnessLevel.ADVANCED -> R.string.preference_level_advanced_detail
        },
    )

/** What a one-rep-max formula is called: `Epley`, `Brzycki`. */
@Composable
@ReadOnlyComposable
fun OneRepMaxFormula.label(): String = stringResource(labelRes())

@StringRes
internal fun OneRepMaxFormula.labelRes(): Int =
    when (this) {
        OneRepMaxFormula.EPLEY -> R.string.preference_one_rep_max_epley
        OneRepMaxFormula.BRZYCKI -> R.string.preference_one_rep_max_brzycki
    }

/** The tradeoff, in one line. */
@Composable
@ReadOnlyComposable
fun OneRepMaxFormula.detail(): String =
    stringResource(
        when (this) {
            OneRepMaxFormula.EPLEY -> R.string.preference_one_rep_max_epley_detail
            OneRepMaxFormula.BRZYCKI -> R.string.preference_one_rep_max_brzycki_detail
        },
    )
