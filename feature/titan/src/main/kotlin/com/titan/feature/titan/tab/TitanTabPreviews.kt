package com.titan.feature.titan.tab

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.BranchScores
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetLean
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanBout
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.ui.theme.TitanTheme
import java.time.Instant

// ─── Previews ───────────────────────────────────────────────────────────────────────────

internal fun previewTitan(tab: SuppliesTab = SuppliesTab.FOOD) =
    TitanTabUiState.Titan(
        petId = 1,
        speciesId = "iron_cub",
        name = "Brick",
        level = 14,
        power = 48,
        activity = TitanActivity.WALK,
        since = at("17:48"),
        recent = listOf(
            TitanBout(TitanActivity.TRAIN, at("16:48"), at("17:48")),
            TitanBout(TitanActivity.EAT, at("16:46"), at("16:48")),
            TitanBout(TitanActivity.REST, at("15:18"), at("16:46")),
        ),
        fuel = 22,
        hungry = true,
        worn = Gear.wornIn(PREVIEW_LOADOUT).map { it.key },
        tab = tab,
        pantry = Collectibles.FOOD.mapIndexed { i, food ->
            PantryEntry(food, count = PREVIEW_STOCK[i], isNew = food.id == "steak", newestFrom = null)
        },
        habitat = Habitat.RING.key,
        gear = Gear.entriesFor(PREVIEW_UNLOCKED, PREVIEW_LOADOUT),
        habitats = Habitat.entriesFor(PREVIEW_UNLOCKED, Habitat.RING.key),
    )

@Preview(name = "Titan tab", widthDp = 390, heightDp = 1200)
@Composable
fun TitanTabPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(previewTitan(), {}, {})
    }
}

@Preview(name = "Titan tab, dark, gear, an egg waiting", widthDp = 390, heightDp = 2600)
@Composable
fun TitanTabDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        TitanTabScreen(previewTitan(SuppliesTab.GEAR).copy(eggs = listOf(PREVIEW_EGG)), {}, {})
    }
}

@Preview(name = "Titan tab, habitat, twice the font", widthDp = 390, heightDp = 2400, fontScale = 2f)
@Composable
fun TitanTabLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(previewTitan(SuppliesTab.HABITAT), {}, {})
    }
}

/** The reveal of a piece of gear, at rest: what is left on screen once the animation has played. */
@Preview(name = "Titan tab, a gear drop revealed", widthDp = 390, heightDp = 800)
@Composable
fun TitanTabGearDropPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(previewTitan().copy(drops = listOf(UnseenDrop("level:15", Gear.SCARF.key, 0))), {}, {})
    }
}

@Preview(name = "Titan tab, a habitat drop revealed, dark", widthDp = 390, heightDp = 800)
@Composable
fun TitanTabHabitatDropDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        TitanTabScreen(
            previewTitan().copy(drops = listOf(UnseenDrop("achievement:first_workout", Habitat.SUMMIT.key, 0))),
            {},
            {},
        )
    }
}

/** Level 22 and not branched yet: the juvenile form, and the lean from its training. */
@Preview(name = "Titan tab, leaning", widthDp = 390, heightDp = 1400)
@Composable
fun TitanTabLeaningPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(
            previewTitan().copy(
                speciesId = "rope_hare",
                name = null,
                level = 22,
                form = PetForm("rope_hare", PetStage.JUVENILE, null),
                lean = PetLean(BranchScores(power = 90.0, engine = 260.0, flow = 60.0), PetBranch.ENGINE),
            ),
            {},
            {},
        )
    }
}

/** A piece of gear revealed on a titan of a species, in its gear: the reveal draws its own form. */
@Preview(name = "Titan tab, a gear drop revealed on a form", widthDp = 390, heightDp = 800)
@Composable
fun TitanTabGearDropOnFormPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(
            previewTitan().copy(
                speciesId = "box_frog",
                form = PetForm("box_frog", PetStage.ADULT, PetBranch.FLOW),
                drops = listOf(UnseenDrop("level:30", Gear.JETPACK.key, 0)),
            ),
            {},
            {},
        )
    }
}

/** A steadfast titan just evolved: the evolution moment, over the tab. */
@Preview(name = "Titan tab, evolved, dark", widthDp = 390, heightDp = 900)
@Composable
fun TitanTabEvolvedPreview() {
    val titan = PetForm("sled_ox", PetStage.TITAN, PetBranch.POWER)
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        TitanTabScreen(
            previewTitan().copy(speciesId = "sled_ox", level = 50, form = titan, steadfast = true, evolution = titan),
            {},
            {},
        )
    }
}

/** An egg hatched beside Brick: the newcomer joins the roster, and is offered the active spot. */
@Preview(name = "Titan tab, a hatched titan offered", widthDp = 390, heightDp = 800)
@Composable
fun TitanTabOfferPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(
            previewTitan().copy(
                titans = 2,
                offer = TitanTabUiState.TitanCard(
                    petId = 2,
                    speciesId = "kettle_ram",
                    name = null,
                    level = 1,
                    form = PetForm("kettle_ram", PetStage.HATCHLING, null),
                ),
            ),
            {},
            {},
        )
    }
}

@Preview(name = "Titan tab, no titan, an egg", widthDp = 390, heightDp = 700)
@Composable
fun TitanTabNoTitanPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        TitanTabScreen(
            TitanTabUiState.NoTitan(
                eggs = listOf(PREVIEW_EGG),
            ),
            {},
            {},
        )
    }
}

private val PREVIEW_EGG = CollectedItem(1, "pet_egg", "session_finished", Instant.parse("2026-11-12T18:00:00Z"))

/** Two drops owned: a piece worn on the back, and a habitat not shown. */
private val PREVIEW_UNLOCKED = setOf(Gear.CAPE.key, Gear.BEANIE.key, Gear.MONOCLE.key, Habitat.SAUNA.key)

private val PREVIEW_LOADOUT = mapOf(
    GearSlot.HEAD.key to Gear.HEADBAND.key,
    GearSlot.EYES.key to Gear.MONOCLE.key,
    GearSlot.BACK.key to Gear.CAPE.key,
)

/** A fixed day, so the times on the stage and in the recent list draw the same every run. */
private fun at(time: String): Long = Instant.parse("2026-11-12T$time:00Z").toEpochMilli()

/** The canvas's pantry, food by food. */
private val PREVIEW_STOCK = listOf(1, 0, 3, 6, 4, 0, 2, 2)
