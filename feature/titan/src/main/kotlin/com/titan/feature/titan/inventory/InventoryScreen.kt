package com.titan.feature.titan.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.HabitatEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanFuel
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TitanTabRow
import com.titan.core.ui.component.titan.TitanFuelRow
import com.titan.core.ui.component.titan.TitanHabitat
import com.titan.core.ui.component.titan.TitanIcons
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.description
import com.titan.core.ui.component.titan.foodLabel
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.needLabel
import com.titan.core.ui.component.titan.petSpeciesLabel
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.core.ui.theme.fuel
import com.titan.feature.titan.R
import com.titan.feature.titan.tab.SuppliesTab
import com.titan.core.ui.R as UiR

@Composable
fun InventoryRoute(
    onBack: () -> Unit,
    viewModel: InventoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    InventoryScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack)
}

/**
 * The inventory (canvas *Inventory*): the titan and its fuel, pinned, over the supplies listed
 * one row each — food to feed, gear to wear, habitats to carry. A locked row has no action and
 * says what it needs.
 *
 * Pushed from the Titan tab's Inventory link, outside the tabs, so it draws its own bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    state: InventoryUiState,
    onEvent: (InventoryEvent) -> Unit,
    onBack: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column {
            TopAppBar(
                title = { Text(stringResource(R.string.titan_inventory)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.titan_inventory_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            when (state) {
                InventoryUiState.Loading -> Box(Modifier.fillMaxSize())

                InventoryUiState.NoTitan -> EmptyState(
                    title = stringResource(R.string.titan_none_title),
                    description = stringResource(R.string.titan_none_body),
                    modifier = Modifier.padding(TitanTheme.spacing.screen),
                )

                is InventoryUiState.Ready -> Ready(state, onEvent)
            }
        }
    }
}

@Composable
private fun Ready(
    state: InventoryUiState.Ready,
    onEvent: (InventoryEvent) -> Unit,
) {
    val name = state.name ?: petSpeciesLabel(state.speciesId)
    Column(
        modifier = Modifier.padding(horizontal = TitanTheme.spacing.screen).padding(top = TitanTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        Preview(state, name)
        TitanTabRow(
            labels = listOf(
                R.string.titan_tab_food,
                R.string.titan_tab_gear,
                R.string.titan_tab_habitat,
            ).map { stringResource(it) },
            selectedIndex = state.tab.ordinal,
            onSelect = { onEvent(InventoryEvent.SelectTab(SuppliesTab.entries[it])) },
        )
        LazyColumn(modifier = Modifier.weight(1f)) {
            when (state.tab) {
                SuppliesTab.FOOD -> items(state.pantry, key = { it.food.id }) { FoodRow(it, state.fuel, onEvent) }

                // One piece worn per slot: the pieces are listed under the slot they share.
                SuppliesTab.GEAR -> state.gear.groupBy { it.gear.slot }.forEach { (slot, pieces) ->
                    item(key = "slot:${slot.key}") { SlotHeader(slot) }
                    items(pieces, key = { it.gear.key }) { GearRow(it, onEvent) }
                }

                SuppliesTab.HABITAT -> items(state.habitats, key = { it.habitat.key }) { HabitatRow(it, onEvent) }
            }
        }
    }
}

/** The titan as it stands, and its fuel: what a feed or a wear changes, kept in view. */
@Composable
private fun Preview(
    state: InventoryUiState.Ready,
    name: String,
) {
    TitanCard {
        Column(modifier = Modifier.padding(TitanTheme.spacing.card)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PREVIEW_HEIGHT.dp)
                    .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small),
            ) {
                state.habitat?.let { TitanHabitat(habitat = it, modifier = Modifier.fillMaxSize()) }
                TitanSprite(
                    activity = state.activity,
                    gear = state.worn,
                    contentDescription = name,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            TitanFuelRow(state.fuel, low = state.fuelLow)
        }
    }
}

@Composable
private fun FoodRow(
    entry: PantryEntry,
    fuel: Int,
    onEvent: (InventoryEvent) -> Unit,
) {
    val name = foodLabel(entry.food.id)
    // What a feed would add now, not the food's nominal value: fuel stops at the maximum.
    val gain = minOf(entry.food.fuel ?: 0, TitanFuel.MAX - fuel)
    val detail: String
    val spoken: String
    if (entry.count == 0) {
        detail = stringResource(R.string.titan_inventory_none_left)
        spoken = detail
    } else {
        detail = stringResource(R.string.titan_inventory_food_detail, gain, entry.count)
        spoken = stringResource(
            R.string.titan_inventory_food_spoken,
            stringResource(UiR.string.titan_vital_fuel),
            gain,
            pluralStringResource(R.plurals.titan_food_left, entry.count, entry.count),
        )
    }
    val colors = TitanTheme.fuel
    SupplyRow(
        TitanIcons.food(entry.food.id),
        colors.container,
        colors.content,
        name,
        detail,
        spoken,
        faint = entry.count == 0,
    ) {
        // Hidden rather than disabled at full fuel: there is nothing to do, not something refused.
        if (entry.count > 0 && fuel < TitanFuel.MAX) {
            val description = stringResource(R.string.titan_feed_description, name)
            OutlinedButton(
                onClick = { onEvent(InventoryEvent.Feed(entry.food.id)) },
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).semantics { contentDescription = description },
            ) { Text(stringResource(R.string.titan_feed).uppercase(), style = TitanTheme.typography.eyebrow) }
        }
    }
}

@Composable
private fun GearRow(
    entry: GearEntry,
    onEvent: (InventoryEvent) -> Unit,
) {
    val name = entry.gear.label()
    // Where it goes, and how it is found while it is not owned: "Back · Rare drop".
    val slot = entry.gear.slot.label()
    val detail = if (entry.owned) slot else "$slot · ${entry.gear.condition.needLabel()}"
    val description = entry.gear.description()
    SupplyRow(
        TitanIcons.of(entry.gear),
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.onSurface,
        name,
        detail,
        listOf(detail, description).joinToString(stringResource(UiR.string.spoken_separator)),
        faint = !entry.owned,
        description = description,
    ) {
        // A worn piece keeps its toggle even when not owned, so one a restore left on can come off.
        if (entry.owned || entry.worn) {
            Toggle(
                selected = entry.worn,
                label = stringResource(if (entry.worn) UiR.string.titan_item_worn else R.string.titan_gear_wear),
                name = name,
                offer = stringResource(R.string.titan_wear_description, name),
                onClick = { onEvent(InventoryEvent.ToggleGear(entry.gear.key)) },
            )
        }
    }
}

/** The slot the pieces under it share, of which the titan wears one at a time. */
@Composable
private fun SlotHeader(slot: GearSlot) {
    Text(
        slot.label().uppercase(),
        style = TitanTheme.typography.eyebrow,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = TitanTheme.spacing.lg, bottom = TitanTheme.spacing.xs)
            .semantics { heading() },
    )
}

@Composable
private fun HabitatRow(
    entry: HabitatEntry,
    onEvent: (InventoryEvent) -> Unit,
) {
    val name = entry.habitat.label()
    val detail = if (entry.owned) null else entry.habitat.condition.needLabel()
    SupplyRow(
        TitanIcons.of(entry.habitat),
        MaterialTheme.colorScheme.surfaceContainerHighest,
        MaterialTheme.colorScheme.onSurface,
        name,
        detail,
        detail,
        faint = !entry.owned,
    ) {
        // A shown backdrop keeps its toggle even when not owned, so one a restore left can go.
        if (entry.owned || entry.shown) {
            Toggle(
                selected = entry.shown,
                label = stringResource(if (entry.shown) UiR.string.titan_item_shown else R.string.titan_habitat_show),
                name = name,
                offer = stringResource(R.string.titan_show_description, name),
                onClick = { onEvent(InventoryEvent.ToggleBackdrop(entry.habitat.key)) },
            )
        }
    }
}

/**
 * A two-state action: selected is a check and a filled chip, so the state is read in its shape
 * and by TalkBack as "selected", never by colour alone.
 *
 * Unselected, it speaks [offer], the action a tap takes. Selected, it speaks [name] and the drawn
 * [label]: a tap there undoes the choice, so an offer to make it again would name the wrong
 * action, and the spoken name has to contain the word on the chip for Voice Access to reach it.
 */
@Composable
private fun Toggle(
    selected: Boolean,
    label: String,
    name: String,
    offer: String,
    onClick: () -> Unit,
) {
    val description = if (selected) {
        listOf(name, label).joinToString(stringResource(UiR.string.spoken_separator))
    } else {
        offer
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label.uppercase(), style = TitanTheme.typography.eyebrow) },
        leadingIcon = if (selected) {
            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else {
            null
        },
        modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).semantics { contentDescription = description },
    )
}

@Composable
@Suppress("LongParameterList")
private fun SupplyRow(
    icon: ImageVector,
    container: Color,
    content: Color,
    name: String,
    detail: String?,
    spokenDetail: String?,
    faint: Boolean,
    description: String? = null,
    action: @Composable () -> Unit,
) {
    val ink = if (faint) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT.dp).padding(vertical = TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Box(
                modifier = Modifier
                    .size(ICON_CIRCLE.dp)
                    .background(
                        if (faint) MaterialTheme.colorScheme.surfaceContainerHighest else container,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (faint) ink else content,
                    modifier = Modifier.size(20.dp),
                )
            }
            // The name and its line are one node, read as the name and the spoken line.
            val spoken = listOfNotNull(name, spokenDetail).joinToString(stringResource(UiR.string.spoken_separator))
            Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = spoken }) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = ink)
                if (detail != null) {
                    Text(
                        detail.uppercase(),
                        style = TitanTheme.typography.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (description != null) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            action()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private const val PREVIEW_HEIGHT = 120
private const val ROW_HEIGHT = 64
private const val ICON_CIRCLE = 36
