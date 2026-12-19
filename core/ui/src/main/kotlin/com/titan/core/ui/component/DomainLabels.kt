package com.titan.core.ui.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.ui.R
import java.util.Locale

/** What a set type is called: `Warm-up`, `Drop set`. */
@Composable
@ReadOnlyComposable
fun SetType.label(): String = stringResource(labelRes())

@StringRes
internal fun SetType.labelRes(): Int =
    when (this) {
        SetType.NORMAL -> R.string.set_type_normal
        SetType.WARMUP -> R.string.set_type_warmup
        SetType.DROP_SET -> R.string.set_type_drop
        SetType.FAILURE -> R.string.set_type_failure
        SetType.INTERVAL -> R.string.set_type_interval
    }

/**
 * The single glyph a set-number cell shows in place of the number — `W`, `D`, `F`, `I` — or null for [SetType.NORMAL],
 * which shows the number itself.
 */
@Composable
@ReadOnlyComposable
fun SetType.markerOrNull(): String? = markerRes()?.let { stringResource(it) }

@StringRes
private fun SetType.markerRes(): Int? =
    when (this) {
        SetType.NORMAL -> null
        SetType.WARMUP -> R.string.set_type_warmup_marker
        SetType.DROP_SET -> R.string.set_type_drop_marker
        SetType.FAILURE -> R.string.set_type_failure_marker
        SetType.INTERVAL -> R.string.set_type_interval_marker
    }

/** What a kind of personal record is called: `Heaviest`, `Most reps`, `1RM`, `Fastest`. */
@Composable
@ReadOnlyComposable
fun PrType.label(): String = stringResource(labelRes())

@StringRes
internal fun PrType.labelRes(): Int =
    when (this) {
        PrType.MAX_WEIGHT -> R.string.pr_max_weight
        PrType.MAX_REPS -> R.string.pr_max_reps
        PrType.MAX_VOLUME -> R.string.pr_max_volume
        PrType.ESTIMATED_1RM -> R.string.pr_estimated_1rm
        PrType.MAX_DISTANCE -> R.string.pr_max_distance
        PrType.BEST_PACE -> R.string.pr_fastest
        PrType.MAX_DURATION -> R.string.pr_max_duration
        PrType.MAX_WEIGHTED_HOLD -> R.string.pr_max_weighted_hold
    }

/** What this record is a record of, as its exercise would say it: `Heaviest`, `Best pace`, `Top speed`. */
@Composable
@ReadOnlyComposable
fun PersonalRecord.label(): String = stringResource(labelRes())

@StringRes
internal fun PersonalRecord.labelRes(): Int =
    when {
        type != PrType.BEST_PACE -> type.labelRes()
        paceStyle == PaceStyle.SPEED -> R.string.pr_top_speed
        else -> R.string.pr_best_pace
    }

/** What a saved template trains, as the chip on a template row: `Strength`, `Mobility`. */
@Composable
@ReadOnlyComposable
fun TemplateCategory.label(): String = stringResource(labelRes())

@StringRes
internal fun TemplateCategory.labelRes(): Int =
    when (this) {
        TemplateCategory.STRENGTH -> R.string.template_category_strength
        TemplateCategory.HYPERTROPHY -> R.string.template_category_hypertrophy
        TemplateCategory.ENDURANCE -> R.string.template_category_endurance
        TemplateCategory.MOBILITY -> R.string.template_category_mobility
        TemplateCategory.GENERAL -> R.string.template_category_general
    }

/** A muscle group as a reader should see it: `Lats`, `Lower back`, `Quads`. */
@Composable
@ReadOnlyComposable
fun MuscleGroup.displayName(): String {
    val labelRes = SEEDED_MUSCLE_LABELS[name.uppercase(Locale.ROOT)]
    return if (labelRes != null) stringResource(labelRes) else prettifiedName()
}

/** `LOWER_BACK` -> `Lower back`, for a group the seed does not know. */
internal fun MuscleGroup.prettifiedName(): String =
    name
        .replace('_', ' ')
        .trim()
        .lowercase(Locale.getDefault())
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }

private val SEEDED_MUSCLE_LABELS: Map<String, Int> = mapOf(
    "ABDOMINALS" to R.string.muscle_abdominals,
    "ABDUCTORS" to R.string.muscle_abductors,
    "ADDUCTORS" to R.string.muscle_adductors,
    "BICEPS" to R.string.muscle_biceps,
    "CALVES" to R.string.muscle_calves,
    "CHEST" to R.string.muscle_chest,
    "FOREARMS" to R.string.muscle_forearms,
    "GLUTES" to R.string.muscle_glutes,
    "HAMSTRINGS" to R.string.muscle_hamstrings,
    "LATS" to R.string.muscle_lats,
    "LOWER_BACK" to R.string.muscle_lower_back,
    "MIDDLE_BACK" to R.string.muscle_middle_back,
    "NECK" to R.string.muscle_neck,
    "QUADRICEPS" to R.string.muscle_quadriceps,
    "SHOULDERS" to R.string.muscle_shoulders,
    "TRAPS" to R.string.muscle_traps,
    "TRICEPS" to R.string.muscle_triceps,
)

/**
 * The rarity band's word: a drop's in the quest log, a species' on the Titan tab. Null is a drop or a species with no
 * catalogue entry, whose band nothing can know.
 */
@Composable
fun Rarity?.label(): String =
    when (this) {
        Rarity.COMMON -> stringResource(R.string.rarity_common)
        Rarity.UNCOMMON -> stringResource(R.string.rarity_uncommon)
        Rarity.RARE -> stringResource(R.string.rarity_rare)
        Rarity.EPIC -> stringResource(R.string.rarity_epic)
        Rarity.LEGENDARY -> stringResource(R.string.rarity_legendary)
        null -> stringResource(R.string.rarity_unknown)
    }
