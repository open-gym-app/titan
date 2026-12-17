package com.titan.feature.titan.inventory

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.InventoryBag
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.theme.TitanTheme

// ─── Previews ───────────────────────────────────────────────────────────────────────────

internal fun previewInventory(
    tab: InventoryTab = InventoryTab.GEAR,
    slot: GearSlot? = null,
    sort: InventorySort = InventorySort.RARITY,
    sheet: String? = null,
): InventoryUiState.Ready {
    val gear = InventoryBag.gear(PREVIEW_OWNED, PREVIEW_LOADOUT)
    val habitats = InventoryBag.habitats(PREVIEW_OWNED, Habitat.RING.key)
    val opened = (gear + habitats).firstOrNull { it.item.key == sheet }
    return InventoryUiState.Ready(
        name = "Brick",
        speciesId = "iron_cub",
        activity = TitanActivity.REST,
        habitat = Habitat.RING.key,
        worn = Gear.wornIn(PREVIEW_LOADOUT).map { it.key },
        wornBySlot = InventoryBag.wornBySlot(PREVIEW_LOADOUT),
        fuel = 22,
        fuelLow = true,
        tab = tab,
        slot = slot,
        sort = sort,
        counts = InventoryBag.counts(gear),
        bag = when (tab) {
            InventoryTab.GEAR -> InventoryBag.sort(InventoryBag.filter(gear, slot), sort)
            InventoryTab.BACKDROPS -> InventoryBag.sort(habitats, sort)
            InventoryTab.FOOD -> emptyList()
        },
        pantry = Collectibles.FOOD.mapIndexed { i, food ->
            PantryEntry(food, count = PREVIEW_STOCK[i], isNew = false, newestFrom = null)
        }.sortedByDescending { it.count > 0 },
        sheet = opened?.let {
            val piece = it.item
            PieceSheet(
                item = it,
                previewWorn = if (piece is Gear) {
                    Gear.wornIn(InventoryBag.wearing(PREVIEW_LOADOUT, piece)).map(Gear::key)
                } else {
                    Gear.wornIn(PREVIEW_LOADOUT).map(Gear::key)
                },
                previewHabitat = if (piece is Habitat) piece.key else Habitat.RING.key,
            )
        },
    )
}

@Preview(name = "Inventory, gear", widthDp = 390, heightDp = 1500)
@Composable
fun InventoryGearPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        InventoryScreen(previewInventory(), {}, {})
    }
}

@Preview(name = "Inventory, gear, head only, dark", widthDp = 390, heightDp = 900)
@Composable
fun InventoryGearDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        InventoryScreen(previewInventory(slot = GearSlot.HEAD, sort = InventorySort.RECENT), {}, {})
    }
}

@Preview(name = "Inventory, backdrops", widthDp = 390, heightDp = 900)
@Composable
fun InventoryBackdropsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        InventoryScreen(previewInventory(InventoryTab.BACKDROPS), {}, {})
    }
}

@Preview(name = "Inventory, food, twice the font", widthDp = 390, heightDp = 1400, fontScale = 2f)
@Composable
fun InventoryFoodLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        InventoryScreen(previewInventory(InventoryTab.FOOD), {}, {})
    }
}

/** The sheet's own content: a bottom sheet is a window of its own, which a screenshot of the screen leaves out. */
@Preview(name = "Inventory, a piece sheet", widthDp = 390, heightDp = 640)
@Composable
fun InventoryPieceSheetPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            val inventory = previewInventory(sheet = Gear.HELMET.key)
            PieceSheetContent(inventory.sheet!!, "Brick", inventory.look) {}
        }
    }
}

@Preview(name = "Inventory, a piece not found yet, dark", widthDp = 390, heightDp = 400)
@Composable
fun InventoryUnknownSheetDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            val inventory = previewInventory(sheet = Gear.JETPACK.key)
            PieceSheetContent(inventory.sheet!!, "Brick", inventory.look) {}
        }
    }
}

/** A titan some weeks in: a few drops found, one new, a backdrop dropped too. */
private val PREVIEW_OWNED = listOf(
    OwnedItem(Gear.BEANIE.key, acquiredAt = 1_790_000_000_000, origin = "level:4", seenAt = 1_790_000_100_000),
    OwnedItem(Gear.HELMET.key, acquiredAt = 1_790_600_000_000, origin = "level:12", seenAt = null),
    OwnedItem(
        Gear.MONOCLE.key,
        acquiredAt = 1_790_300_000_000,
        origin = "achievement:ten_sessions",
        seenAt = 1_790_400_000_000,
    ),
    OwnedItem(Gear.CAPE.key, acquiredAt = 1_789_000_000_000, origin = null, seenAt = 1_789_000_000_000),
    OwnedItem(Habitat.SAUNA.key, acquiredAt = 1_790_500_000_000, origin = "level:9", seenAt = null),
)

private val PREVIEW_LOADOUT = mapOf(
    GearSlot.HEAD.key to Gear.BEANIE.key,
    GearSlot.EYES.key to Gear.MONOCLE.key,
    GearSlot.BACK.key to Gear.CAPE.key,
)

/** The canvas's pantry, food by food. */
private val PREVIEW_STOCK = listOf(1, 0, 3, 6, 4, 0, 2, 2)
