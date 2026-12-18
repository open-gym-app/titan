package com.titan.core.ui.component.titan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.Unlockable
import com.titan.core.ui.R

/*
 * The titan's vocabulary, labelled once in `:core:ui` because the tab, the dock, the sheet, the
 * inventory and the spar screen all draw it — the rule DomainLabels.kt states. Each id this
 * build cannot name has an "unknown" answer rather than a throw.
 */

@Composable
@ReadOnlyComposable
fun TitanActivity.label(): String =
    stringResource(
        when (this) {
            TitanActivity.IDLE -> R.string.titan_activity_idle
            TitanActivity.WALK -> R.string.titan_activity_walk
            TitanActivity.RUN -> R.string.titan_activity_run
            TitanActivity.SWIM -> R.string.titan_activity_swim
            TitanActivity.TRAIN -> R.string.titan_activity_train
            TitanActivity.REST -> R.string.titan_activity_rest
            TitanActivity.EAT -> R.string.titan_activity_eat
        },
    )

@Composable
@ReadOnlyComposable
@Suppress("CyclomaticComplexMethod") // One branch per piece of gear.
fun Gear.label(): String =
    stringResource(
        when (this) {
            Gear.HEADBAND -> R.string.titan_gear_headband
            Gear.CROWN -> R.string.titan_gear_crown
            Gear.CAP -> R.string.titan_gear_cap
            Gear.BEANIE -> R.string.titan_gear_beanie
            Gear.HELMET -> R.string.titan_gear_helmet
            Gear.LAUREL -> R.string.titan_gear_laurel
            Gear.SHADES -> R.string.titan_gear_shades
            Gear.GOGGLES -> R.string.titan_gear_goggles
            Gear.GLASSES -> R.string.titan_gear_glasses
            Gear.EYE_PATCH -> R.string.titan_gear_eye_patch
            Gear.MONOCLE -> R.string.titan_gear_monocle
            Gear.STAR_SHADES -> R.string.titan_gear_star_shades
            Gear.SCARF -> R.string.titan_gear_scarf
            Gear.BANDANA -> R.string.titan_gear_bandana
            Gear.WHISTLE -> R.string.titan_gear_whistle
            Gear.TOWEL -> R.string.titan_gear_towel
            Gear.CHAIN -> R.string.titan_gear_chain
            Gear.MEDAL -> R.string.titan_gear_medal
            Gear.BACKPACK -> R.string.titan_gear_backpack
            Gear.YOGA_MAT -> R.string.titan_gear_yoga_mat
            Gear.CAPE -> R.string.titan_gear_cape
            Gear.WINGS -> R.string.titan_gear_wings
            Gear.JETPACK -> R.string.titan_gear_jetpack
            Gear.CHALK -> R.string.titan_gear_chalk
            Gear.GLOVES -> R.string.titan_gear_gloves
            Gear.WRAPS -> R.string.titan_gear_wraps
            Gear.SHAKER -> R.string.titan_gear_shaker
            Gear.KETTLEBELL -> R.string.titan_gear_kettlebell
            Gear.BOXING_GLOVES -> R.string.titan_gear_boxing_gloves
        },
    )

/** What [this] piece is, in a line, for the gear list. */
@Composable
@ReadOnlyComposable
@Suppress("CyclomaticComplexMethod") // One branch per piece of gear.
fun Gear.description(): String =
    stringResource(
        when (this) {
            Gear.HEADBAND -> R.string.titan_gear_headband_description
            Gear.CROWN -> R.string.titan_gear_crown_description
            Gear.CAP -> R.string.titan_gear_cap_description
            Gear.BEANIE -> R.string.titan_gear_beanie_description
            Gear.HELMET -> R.string.titan_gear_helmet_description
            Gear.LAUREL -> R.string.titan_gear_laurel_description
            Gear.SHADES -> R.string.titan_gear_shades_description
            Gear.GOGGLES -> R.string.titan_gear_goggles_description
            Gear.GLASSES -> R.string.titan_gear_glasses_description
            Gear.EYE_PATCH -> R.string.titan_gear_eye_patch_description
            Gear.MONOCLE -> R.string.titan_gear_monocle_description
            Gear.STAR_SHADES -> R.string.titan_gear_star_shades_description
            Gear.SCARF -> R.string.titan_gear_scarf_description
            Gear.BANDANA -> R.string.titan_gear_bandana_description
            Gear.WHISTLE -> R.string.titan_gear_whistle_description
            Gear.TOWEL -> R.string.titan_gear_towel_description
            Gear.CHAIN -> R.string.titan_gear_chain_description
            Gear.MEDAL -> R.string.titan_gear_medal_description
            Gear.BACKPACK -> R.string.titan_gear_backpack_description
            Gear.YOGA_MAT -> R.string.titan_gear_yoga_mat_description
            Gear.CAPE -> R.string.titan_gear_cape_description
            Gear.WINGS -> R.string.titan_gear_wings_description
            Gear.JETPACK -> R.string.titan_gear_jetpack_description
            Gear.CHALK -> R.string.titan_gear_chalk_description
            Gear.GLOVES -> R.string.titan_gear_gloves_description
            Gear.WRAPS -> R.string.titan_gear_wraps_description
            Gear.SHAKER -> R.string.titan_gear_shaker_description
            Gear.KETTLEBELL -> R.string.titan_gear_kettlebell_description
            Gear.BOXING_GLOVES -> R.string.titan_gear_boxing_gloves_description
        },
    )

@Composable
@ReadOnlyComposable
fun Habitat.label(): String =
    stringResource(
        when (this) {
            Habitat.TRACK -> R.string.titan_habitat_track
            Habitat.RACK -> R.string.titan_habitat_rack
            Habitat.POOL -> R.string.titan_habitat_pool
            Habitat.RING -> R.string.titan_habitat_ring
            Habitat.SAUNA -> R.string.titan_habitat_sauna
            Habitat.TRAIL -> R.string.titan_habitat_trail
            Habitat.DOJO -> R.string.titan_habitat_dojo
            Habitat.SUMMIT -> R.string.titan_habitat_summit
        },
    )

/** A piece of gear's or a habitat's name. */
@Composable
@ReadOnlyComposable
fun Unlockable.label(): String =
    when (this) {
        is Gear -> label()
        is Habitat -> label()
        else -> stringResource(R.string.titan_need_drop)
    }

/** The part of the body a slot is worn on: "Head", "Eyes", "Neck", "Back", "Hands". */
@Composable
@ReadOnlyComposable
fun GearSlot.label(): String =
    stringResource(
        when (this) {
            GearSlot.HEAD -> R.string.titan_slot_head
            GearSlot.EYES -> R.string.titan_slot_eyes
            GearSlot.NECK -> R.string.titan_slot_neck
            GearSlot.BACK -> R.string.titan_slot_back
            GearSlot.HANDS -> R.string.titan_slot_hands
        },
    )

/** A food's name, by its collectible id, or "Unknown food" for one this build cannot name. */
@Composable
@ReadOnlyComposable
fun foodLabel(id: String): String =
    stringResource(
        when (id) {
            "steak" -> R.string.titan_food_steak
            "rice" -> R.string.titan_food_rice
            "shake" -> R.string.titan_food_shake
            "eggs" -> R.string.titan_food_eggs
            "oats" -> R.string.titan_food_oats
            "honey" -> R.string.titan_food_honey
            "banana" -> R.string.titan_food_banana
            "berries" -> R.string.titan_food_berries
            else -> R.string.titan_food_unknown
        },
    )

/** A titan's species name, by its id, or "Unknown titan" for one this build cannot name. */
@Composable
@ReadOnlyComposable
fun petSpeciesLabel(id: String): String =
    stringResource(
        when (id) {
            "iron_cub" -> R.string.titan_species_iron_cub
            "chalk_sprite" -> R.string.titan_species_chalk_sprite
            "rope_hare" -> R.string.titan_species_rope_hare
            "roller_pup" -> R.string.titan_species_roller_pup
            "plate_tortoise" -> R.string.titan_species_plate_tortoise
            "box_frog" -> R.string.titan_species_box_frog
            "sandbag_badger" -> R.string.titan_species_sandbag_badger
            "kettle_ram" -> R.string.titan_species_kettle_ram
            "sled_ox" -> R.string.titan_species_sled_ox
            "barbell_drake" -> R.string.titan_species_barbell_drake
            "metronome_mantis" -> R.string.titan_species_metronome_mantis
            "atlas" -> R.string.titan_species_atlas
            else -> R.string.titan_species_unknown
        },
    )

/**
 * What a titan is called: its [nickname], else the name of the [form] it has taken, else — for a
 * species or form this build has no name for — its species' name.
 */
@Composable
@ReadOnlyComposable
fun titanName(
    nickname: String?,
    speciesId: String,
    form: PetForm?,
): String =
    nickname ?: form?.let { TITAN_FORM_ART[it.key] }?.let { stringResource(it.name) } ?: petSpeciesLabel(speciesId)

@Composable
@ReadOnlyComposable
fun PetBranch.label(): String =
    stringResource(
        when (this) {
            PetBranch.POWER -> R.string.titan_branch_power
            PetBranch.ENGINE -> R.string.titan_branch_engine
            PetBranch.FLOW -> R.string.titan_branch_flow
        },
    )

/** How grown a titan is, as the roster names it: "Hatchling", "Juvenile", "Adult", "Titan". */
@Composable
@ReadOnlyComposable
fun PetStage.label(): String =
    stringResource(
        when (this) {
            PetStage.HATCHLING -> R.string.titan_stage_hatchling
            PetStage.JUVENILE -> R.string.titan_stage_juvenile
            PetStage.ADULT -> R.string.titan_stage_adult
            PetStage.TITAN -> R.string.titan_stage_titan
        },
    )

/** How something not owned yet is found: "Common drop", "Rare drop", "Epic drop". */
@Composable
@ReadOnlyComposable
fun UnlockCondition.needLabel(): String =
    stringResource(
        when (this) {
            UnlockCondition.FromHatch -> R.string.titan_owned

            is UnlockCondition.Drop -> when (rarity) {
                Rarity.COMMON -> R.string.titan_need_drop_common
                Rarity.RARE -> R.string.titan_need_drop_rare
                Rarity.EPIC -> R.string.titan_need_drop_epic
                else -> R.string.titan_need_drop
            }
        },
    )
