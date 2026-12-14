package com.titan.core.ui.component.titan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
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
fun Gear.label(): String =
    stringResource(
        when (this) {
            Gear.HEADBAND -> R.string.titan_gear_headband
            Gear.SHADES -> R.string.titan_gear_shades
            Gear.CROWN -> R.string.titan_gear_crown
            Gear.CHALK -> R.string.titan_gear_chalk
            Gear.CAP -> R.string.titan_gear_cap
            Gear.CAPE -> R.string.titan_gear_cape
            Gear.SCARF -> R.string.titan_gear_scarf
            Gear.MEDAL -> R.string.titan_gear_medal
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
            "plate_tortoise" -> R.string.titan_species_plate_tortoise
            "kettle_ram" -> R.string.titan_species_kettle_ram
            "barbell_drake" -> R.string.titan_species_barbell_drake
            "atlas" -> R.string.titan_species_atlas
            else -> R.string.titan_species_unknown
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
