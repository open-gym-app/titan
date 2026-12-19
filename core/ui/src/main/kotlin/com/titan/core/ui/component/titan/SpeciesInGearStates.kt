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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.preview.NamedStates
import com.titan.core.ui.theme.TitanTheme

internal class SpeciesInGearStates :
    NamedStates<String>(
        "iron_cub" to "iron_cub",
        "chalk_sprite" to "chalk_sprite",
        "rope_hare" to "rope_hare",
        "roller_pup" to "roller_pup",
        "plate_tortoise" to "plate_tortoise",
        "box_frog" to "box_frog",
        "sandbag_badger" to "sandbag_badger",
        "kettle_ram" to "kettle_ram",
        "sled_ox" to "sled_ox",
        "barbell_drake" to "barbell_drake",
        "metronome_mantis" to "metronome_mantis",
        "atlas" to "atlas",
    )

@Preview(name = "Titan forms in gear", widthDp = GEAR_SHEET_WIDTH, heightDp = GEAR_SHEET_HEIGHT)
@Composable
fun SpeciesInGearStatesPreview(@PreviewParameter(SpeciesInGearStates::class) speciesId: String) {
    FormsInGear(speciesId)
}

/**
 * Every form of the species [speciesId], a row each, in every piece of gear: each column an outfit of one piece a slot.
 */
@Composable
private fun FormsInGear(speciesId: String) {
    val species = PetSpeciesCatalogue.ALL.first { it.id == speciesId }
    TitanTheme(reducedMotion = true) {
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

/** The gear sheets' outfits: the nth piece of every slot. */
private val OUTFITS: List<List<String>> =
    Gear.entries.groupBy { it.slot }.values.let { slots ->
        (0 until slots.maxOf { it.size }).map { n -> slots.mapNotNull { it.getOrNull(n)?.key } }
    }
private const val GEAR_SHEET_WIDTH = 800
private const val GEAR_SHEET_HEIGHT = 700
private const val GEARED_HEIGHT = 80
