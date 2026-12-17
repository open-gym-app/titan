package com.titan.core.ui.component.titan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.theme.TitanTheme

/*
 * The gear sheets: one per species, every form of it in every piece of gear, so each piece's fit
 * (see [FormGear]) is seen on each body.
 */

@Preview(name = "Titan forms in gear, iron_cub", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearIronCubPreview() {
    FormsInGear("iron_cub")
}

@Preview(name = "Titan forms in gear, chalk_sprite", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearChalkSpritePreview() {
    FormsInGear("chalk_sprite")
}

@Preview(name = "Titan forms in gear, rope_hare", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearRopeHarePreview() {
    FormsInGear("rope_hare")
}

@Preview(name = "Titan forms in gear, roller_pup", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearRollerPupPreview() {
    FormsInGear("roller_pup")
}

@Preview(name = "Titan forms in gear, plate_tortoise", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearPlateTortoisePreview() {
    FormsInGear("plate_tortoise")
}

@Preview(name = "Titan forms in gear, box_frog", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearBoxFrogPreview() {
    FormsInGear("box_frog")
}

@Preview(name = "Titan forms in gear, sandbag_badger", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearSandbagBadgerPreview() {
    FormsInGear("sandbag_badger")
}

@Preview(name = "Titan forms in gear, kettle_ram", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearKettleRamPreview() {
    FormsInGear("kettle_ram")
}

@Preview(name = "Titan forms in gear, sled_ox", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearSledOxPreview() {
    FormsInGear("sled_ox")
}

@Preview(name = "Titan forms in gear, barbell_drake", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearBarbellDrakePreview() {
    FormsInGear("barbell_drake")
}

@Preview(name = "Titan forms in gear, metronome_mantis", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearMetronomeMantisPreview() {
    FormsInGear("metronome_mantis")
}

@Preview(name = "Titan forms in gear, atlas", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun TitanFormsGearAtlasPreview() {
    FormsInGear("atlas")
}

/**
 * Every form of the species [speciesId], a row each, in every piece of gear: each column an outfit
 * of one piece a slot, so the outfits between them wear all of it.
 */
@Composable
private fun FormsInGear(speciesId: String) {
    val species = PetSpeciesCatalogue.ALL.first { it.id == speciesId }
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(TitanTheme.spacing.sm)) {
                PetEvolution.formsOf(species).forEach { form ->
                    Row {
                        OUTFITS.forEach { outfit ->
                            TitanSprite(
                                activity = TitanActivity.IDLE,
                                look = TitanLook(form = form, gear = outfit, steadfast = false),
                                contentDescription = form.key,
                                bare = true,
                                modifier = Modifier.weight(1f).height(GEARED_HEIGHT.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The gear sheets' outfits: the nth piece of every slot, so every piece is in one. */
private val OUTFITS: List<List<String>> =
    Gear.entries.groupBy { it.slot }.values.let { slots ->
        (0 until slots.maxOf { it.size }).map { n -> slots.mapNotNull { it.getOrNull(n)?.key } }
    }
private const val GEAR_SHEET_WIDTH = 800
private const val GEAR_SHEET_HEIGHT = 700
private const val GEARED_HEIGHT = 80
