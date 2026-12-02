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

/*
 * The display names of the domain enums the shared components render.
 *
 * Extension functions in `:core:ui` rather than a `labelRes` on the enum, for the reason
 * `:feature:settings`' own labels file gives: the domain is a plain Kotlin library with no
 * Android on its classpath and no business knowing what a string resource is.
 *
 * They live *here* rather than in a feature because more than one feature renders each of
 * them — a set type appears in the active session and in the summary, a muscle group in the
 * library, the exercise detail and the stats hub — and the point of `:core:ui` is that the
 * second one does not get to spell it differently.
 *
 * How an *exercise* describes itself — its equipment, discipline, mechanic, difficulty and
 * what a set of it records — is the same rule in `ExerciseLabels.kt`, split off because five
 * enums about one subject is a file.
 *
 * Every `when` is exhaustive, so a value added to one of these enums is a compile error here
 * rather than a blank chip on three screens.
 */

/**
 * What a set type is called: `Warm-up`, `Drop set`.
 *
 * [SetType.NORMAL] has a name (`Standard set`) because a screen reader has to say *something*, and
 * because the type menu lists all five — but no *row* draws it: an unmarked set shows its number.
 * See [SetType.markerOrNull], which is the visual half of this pair.
 *
 * `Standard` rather than the `Working set` this said first, which collided with `Warm-up` on the
 * one letter either of them gets in a set row.
 */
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
 * The single glyph a set-number cell shows in place of the number — `W`, `D`, `F`, `I` — or
 * null for [SetType.NORMAL], which shows the number itself.
 *
 * A letter rather than an icon, because the cell it replaces is 28dp wide and already carries the
 * only other thing that could go there. It is a letter *on a tint* rather than a letter alone —
 * which tint is `SetTypeMarker`'s, and is what makes four one-character marks tell each other apart
 * at arm's length. Null is the *normal* case, so a caller reading `?: setNumber` is reading the
 * rule.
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

/**
 * What a *kind* of personal record is called: `Heaviest`, `Most reps`, `1RM`, `Fastest`.
 *
 * The short form on purpose — it is read inside a badge next to the figure it qualifies, and
 * "Estimated one-rep max" in that position is a sentence where a tag belongs.
 *
 * For a kind on its own, with no record in hand — the records list's filter. A record is named by
 * [PersonalRecord.label], which can say more: [PrType.BEST_PACE] is `Fastest` here because the
 * filter covers runs and rides alike, and `Best pace` or `Top speed` on a record of one of them.
 */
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

/**
 * What this record is a record *of*, as its exercise would say it: `Heaviest`, `Best pace`,
 * `Top speed`.
 *
 * [PrType.label] for every kind but [PrType.BEST_PACE], whose name follows how the figure beside
 * it is drawn — see [PaceStyle]. A ride's record reads `Top speed` over `30.0 km/h`, and a label
 * of `Best pace` over a speed would be the one word on the row that disagrees with the number.
 */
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

/**
 * What a saved template trains, as the chip on a template row: `Strength`, `Mobility`.
 *
 * There is deliberately no label for the absent category. `null` means the user was never
 * asked — a template saved from a finished session before it had one — and a chip reading
 * "General" would put words in their mouth that [TemplateCategory.GENERAL] means them to
 * have chosen. A row draws no chip at all; see [TemplateCategory].
 */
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

/**
 * A muscle group as a reader should see it: `Lats`, `Lower back`, `Quads`.
 *
 * Unlike everything else in this file the input is not an enum — [MuscleGroup] is a row, and
 * its [MuscleGroup.name] is the seed's `SCREAMING_SNAKE` key (`MIDDLE_BACK`, `QUADRICEPS`).
 * Those seventeen keys are the taxonomy in `tools/seed/generate_seed.py` and they are
 * translated; anything else is a group the *user* authored, and the only honest thing to show
 * for that is what they typed, tidied — see [prettifiedName].
 *
 * The lookup is on the name rather than on the row id because ids are local rowids assigned
 * by the seed's own ordering: reordering the list in the generator renumbers them, and a
 * table keyed on the number would then be quietly wrong on every device seeded before the
 * change.
 */
@Composable
@ReadOnlyComposable
fun MuscleGroup.displayName(): String {
    val labelRes = SEEDED_MUSCLE_LABELS[name.uppercase(Locale.ROOT)]
    return if (labelRes != null) stringResource(labelRes) else prettifiedName()
}

/**
 * `LOWER_BACK` -> `Lower back`, for a group the seed does not know.
 *
 * Sentence case rather than title case: it is a fallback for a name a user typed, and a
 * user who typed `rear delts` should not be shown `Rear Delts`.
 */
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
 * The rarity band's word: a drop's in the quest log, a species' on the Titan tab.
 *
 * Exhaustive over [Rarity] with a separate `null` arm rather than an `else`, so a band added to
 * the domain stops this compiling instead of shipping a drop labelled "Unknown". Null is a drop
 * or a species with no catalogue entry, whose band nothing can know.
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
