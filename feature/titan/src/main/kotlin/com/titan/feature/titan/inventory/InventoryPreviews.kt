package com.titan.feature.titan.inventory

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.tab.SuppliesTab

// ─── Previews ───────────────────────────────────────────────────────────────────────────

internal fun previewInventory(tab: SuppliesTab = SuppliesTab.FOOD) =
    InventoryUiState.Ready(
        name = "Brick",
        speciesId = "iron_cub",
        activity = TitanActivity.REST,
        habitat = Gear.RING.key,
        head = "headband",
        face = null,
        fuel = 22,
        fuelLow = true,
        tab = tab,
        pantry = Collectibles.FOOD.mapIndexed { i, food ->
            PantryEntry(food, count = PREVIEW_STOCK[i], isNew = false, newestFrom = null)
        }.sortedByDescending { it.count > 0 },
        gear = Gear.entriesIn(Gear.WORN_ON_BODY, PREVIEW_UNLOCKED, PREVIEW_LOADOUT),
        habitats = Gear.entriesIn(setOf(GearSlot.HABITAT), PREVIEW_UNLOCKED, PREVIEW_LOADOUT),
    )

@Preview(name = "Inventory, food", widthDp = 390, heightDp = 900)
@Composable
fun InventoryFoodPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        InventoryScreen(previewInventory(), {}, {})
    }
}

@Preview(name = "Inventory, gear, dark", widthDp = 390, heightDp = 900)
@Composable
fun InventoryGearDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        InventoryScreen(previewInventory(SuppliesTab.GEAR), {}, {})
    }
}

@Preview(name = "Inventory, habitat, twice the font", widthDp = 390, heightDp = 1400, fontScale = 2f)
@Composable
fun InventoryHabitatLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        InventoryScreen(previewInventory(SuppliesTab.HABITAT), {}, {})
    }
}

/** A new titan: it owns what it hatched with and nothing more. */
private val PREVIEW_UNLOCKED = emptySet<String>()

private val PREVIEW_LOADOUT = mapOf(GearSlot.HEAD.key to Gear.HEADBAND.key, GearSlot.HABITAT.key to Gear.RING.key)

/** The canvas's pantry, food by food. */
private val PREVIEW_STOCK = listOf(1, 0, 3, 6, 4, 0, 2, 2)
