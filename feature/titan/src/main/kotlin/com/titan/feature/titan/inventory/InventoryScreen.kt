package com.titan.feature.titan.inventory

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.CollectionCount
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.InventoryItem
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.ItemOrigin
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanFuel
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TitanTabRow
import com.titan.core.ui.component.label
import com.titan.core.ui.component.titan.TitanFuelRow
import com.titan.core.ui.component.titan.TitanHabitat
import com.titan.core.ui.component.titan.TitanIcons
import com.titan.core.ui.component.titan.TitanLook
import com.titan.core.ui.component.titan.TitanLookKey
import com.titan.core.ui.component.titan.TitanPieceArt
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.description
import com.titan.core.ui.component.titan.foodLabel
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.titanName
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.core.ui.theme.fuel
import com.titan.feature.titan.R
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
 * The inventory: the titan dressed at the top, a button for each body slot around it, and the bag
 * below — every piece of gear and every backdrop, found or not, and the food the titan eats.
 *
 * A slot button filters the bag to that slot, as its chip does. A cell opens the piece's sheet,
 * which previews the titan wearing it and equips or removes it; equipping swaps it onto the slot
 * button with a short animation, or none with reduced motion.
 *
 * Pushed from the Titan tab, outside the tabs, so it draws its own bar.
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
    val ready = state as? InventoryUiState.Ready
    val sheet = ready?.sheet
    if (sheet != null) {
        val name = titanName(ready.name, ready.speciesId, ready.form)
        ModalBottomSheet(onDismissRequest = { onEvent(InventoryEvent.CloseSheet) }) {
            PieceSheetContent(sheet, name, ready.look, onEvent)
        }
    }
}

@Composable
private fun Ready(
    state: InventoryUiState.Ready,
    onEvent: (InventoryEvent) -> Unit,
) {
    val name = titanName(state.name, state.speciesId, state.form)
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = TitanTheme.spacing.screen,
            vertical = TitanTheme.spacing.lg,
        ),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        full("dressed") { DressedTitan(state, name, onEvent) }
        full("tabs") {
            TitanTabRow(
                labels = listOf(
                    R.string.titan_inventory_tab_gear,
                    R.string.titan_inventory_tab_backdrops,
                    R.string.titan_tab_food,
                ).map { stringResource(it) },
                selectedIndex = state.tab.ordinal,
                onSelect = { onEvent(InventoryEvent.SelectTab(InventoryTab.entries[it])) },
                modifier = Modifier.padding(top = TitanTheme.spacing.md),
            )
        }
        when (state.tab) {
            InventoryTab.GEAR -> {
                full("filters") { SlotFilters(state.counts, state.slot, onEvent) }
                full("sort") { SortRow(state.sort, onEvent) }
                bag(state.bag, state.form, onEvent)
            }

            InventoryTab.BACKDROPS -> {
                full("sort") { SortRow(state.sort, onEvent) }
                bag(state.bag, state.form, onEvent)
            }

            InventoryTab.FOOD -> state.pantry.forEach { entry ->
                full("food:${entry.food.id}") { FoodRow(entry, state.fuel, onEvent) }
            }
        }
    }
}

private fun LazyGridScope.full(
    key: String,
    content: @Composable () -> Unit,
) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

private fun LazyGridScope.bag(
    items: List<InventoryItem>,
    form: PetForm?,
    onEvent: (InventoryEvent) -> Unit,
) = items(items, key = { it.item.key }) { item ->
    BagCell(item, form, onClick = { onEvent(InventoryEvent.Open(item.item.key)) })
}

// ─── The dressed titan ───────────────────────────────────────────────────────────────────────

/** The titan in front of its backdrop, its five slots around it, and its fuel. */
@Composable
private fun DressedTitan(
    state: InventoryUiState.Ready,
    name: String,
    onEvent: (InventoryEvent) -> Unit,
) {
    TitanCard {
        Column(modifier = Modifier.padding(TitanTheme.spacing.card)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SlotColumn(LEFT_SLOTS, state, onEvent)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(STAGE_HEIGHT.dp)
                        .padding(horizontal = TitanTheme.spacing.sm)
                        .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small),
                ) {
                    state.habitat?.let { TitanHabitat(habitat = it, modifier = Modifier.fillMaxSize()) }
                    TitanSprite(
                        activity = TitanActivity.IDLE,
                        look = state.look,
                        contentDescription = name,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                SlotColumn(RIGHT_SLOTS, state, onEvent)
            }
            TitanFuelRow(state.fuel, low = state.fuelLow)
        }
    }
}

@Composable
private fun SlotColumn(
    slots: List<GearSlot>,
    state: InventoryUiState.Ready,
    onEvent: (InventoryEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
        slots.forEach { slot ->
            // The filter outlives a switch to another tab, where no slot reads as selected.
            val selected = state.tab == InventoryTab.GEAR && state.slot == slot
            SlotButton(
                slot = slot,
                worn = state.wornBySlot[slot],
                look = state.look,
                selected = selected,
                onClick = { onEvent(InventoryEvent.SelectSlot(if (selected) null else slot)) },
            )
        }
    }
}

/**
 * One body slot: the piece worn there, or an empty outline. A tap filters the bag to the slot; a
 * second tap shows every slot again. A new piece swaps in with a short pop.
 *
 * @param look the titan the slot belongs to: the piece is drawn as its form wears it, and the
 *   button carries it as [TitanLookKey].
 */
@Composable
private fun SlotButton(
    slot: GearSlot,
    worn: Gear?,
    look: TitanLook,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val slotName = slot.label()
    val spoken = if (worn != null) {
        stringResource(R.string.titan_inventory_slot_worn, slotName, worn.label())
    } else {
        stringResource(R.string.titan_inventory_slot_empty, slotName)
    }
    val action = stringResource(R.string.titan_inventory_slot_action, slotName)
    val reducedMotion = LocalReducedMotion.current
    val shape = MaterialTheme.shapes.small
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                this.selected = selected
                this[TitanLookKey] = look
                onClick(label = action) {
                    onClick()
                    true
                }
            },
    ) {
        Box(
            modifier = Modifier
                .size(SLOT_SIZE.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = worn,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val enter = fadeIn(tween(SWAP_MILLIS)) + scaleIn(tween(SWAP_MILLIS), initialScale = SWAP_SCALE)
                        val exit = fadeOut(tween(SWAP_MILLIS)) + scaleOut(tween(SWAP_MILLIS), targetScale = SWAP_SCALE)
                        enter togetherWith exit
                    }
                },
                label = "slot ${slot.key}",
            ) { piece ->
                if (piece != null) {
                    TitanPieceArt(piece, look.form, modifier = Modifier.size(SLOT_ART.dp))
                } else {
                    Icon(
                        TitanIcons.of(SLOT_ICON.getValue(slot)),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
        Text(
            slotName.uppercase(),
            style = TitanTheme.typography.eyebrow,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

// ─── The bag ─────────────────────────────────────────────────────────────────────────────────

/** All, then a chip per slot with how much of it is found: "Head 3/6". */
@Composable
private fun SlotFilters(
    counts: List<CollectionCount>,
    selected: GearSlot?,
    onEvent: (InventoryEvent) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        counts.forEach { count ->
            val name = count.slot?.label() ?: stringResource(R.string.titan_inventory_all)
            val spoken = stringResource(R.string.titan_inventory_count_spoken, name, count.owned, count.total)
            FilterChip(
                selected = count.slot == selected,
                onClick = { onEvent(InventoryEvent.SelectSlot(count.slot)) },
                label = { Text(stringResource(R.string.titan_inventory_count, name, count.owned, count.total)) },
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).semantics { contentDescription = spoken },
            )
        }
    }
}

@Composable
private fun SortRow(
    sort: InventorySort,
    onEvent: (InventoryEvent) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
        InventorySort.entries.forEach { option ->
            val word = stringResource(
                when (option) {
                    InventorySort.RARITY -> R.string.titan_inventory_sort_rarity
                    InventorySort.RECENT -> R.string.titan_inventory_sort_recent
                },
            )
            val spoken = stringResource(R.string.titan_inventory_sort_spoken, word)
            FilterChip(
                selected = option == sort,
                onClick = { onEvent(InventoryEvent.SelectSort(option)) },
                label = { Text(word.uppercase(), style = TitanTheme.typography.eyebrow) },
                leadingIcon = if (option == sort) {
                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else {
                    null
                },
                modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).semantics { contentDescription = spoken },
            )
        }
    }
}

/**
 * One piece in the bag. Its rarity is its border's emphasis — the accent for rare, a heavier accent
 * for epic — and its word in the spoken line, never a hue of its own. A dot while it is new, a
 * check while it is worn or shown, and its slot always written under it. A piece not found yet is
 * its grey silhouette and a "?", and says nothing of how it is found.
 */
@Composable
private fun BagCell(
    entry: InventoryItem,
    form: PetForm?,
    onClick: () -> Unit,
) {
    val slotWord = entry.slot?.label() ?: stringResource(R.string.titan_inventory_backdrop)
    val name = entry.item.label()
    val spoken = if (entry.owned) {
        listOfNotNull(
            name,
            slotWord,
            entry.rarity?.label(),
            stringResource(
                if (entry.item is Gear) UiR.string.titan_item_worn else UiR.string.titan_item_shown,
            ).takeIf { entry.active },
            stringResource(UiR.string.titan_item_new).takeIf { entry.isNew },
        ).joinToString(stringResource(UiR.string.spoken_separator))
    } else {
        listOf(
            slotWord,
            stringResource(R.string.titan_inventory_unknown),
        ).joinToString(stringResource(UiR.string.spoken_separator))
    }
    val shape = MaterialTheme.shapes.small
    val (borderWidth, borderColor) = border(entry)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                selected = entry.active
                onClick {
                    onClick()
                    true
                }
            }
            .padding(TitanTheme.spacing.xs),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(MARK_SIZE.dp), verticalAlignment = Alignment.CenterVertically) {
            if (entry.isNew) Box(Modifier.size(NEW_DOT.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
            Box(Modifier.weight(1f))
            if (entry.active) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(MARK_SIZE.dp),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(ART_RATIO), contentAlignment = Alignment.Center) {
            PieceArt(entry, form, Modifier.fillMaxSize())
            if (!entry.owned) {
                Text(
                    "?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            if (entry.owned) name else "?",
            style = MaterialTheme.typography.labelMedium,
            color = if (entry.owned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            slotWord.uppercase(),
            style = TitanTheme.typography.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun border(entry: InventoryItem): Pair<Dp, Color> =
    when {
        !entry.owned -> 1.dp to MaterialTheme.colorScheme.outlineVariant
        entry.rarity == Rarity.EPIC -> 2.dp to MaterialTheme.colorScheme.primary
        entry.rarity == Rarity.RARE -> 1.dp to MaterialTheme.colorScheme.primary
        else -> 1.dp to MaterialTheme.colorScheme.outline
    }

/** The piece's own art: gear from its pixels, a backdrop drawn small; grey and hidden while not found. */
@Composable
private fun PieceArt(
    entry: InventoryItem,
    form: PetForm?,
    modifier: Modifier,
) {
    when (val item = entry.item) {
        is Gear -> TitanPieceArt(
            item,
            form,
            modifier = modifier.padding(TitanTheme.spacing.sm),
            silhouette = !entry.owned,
        )

        is Habitat -> if (entry.owned) {
            TitanHabitat(habitat = item.key, modifier = modifier)
        } else {
            Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraSmall))
        }
    }
}

// ─── The piece sheet ─────────────────────────────────────────────────────────────────────────

/**
 * One piece, opened: the titan wearing it (or in front of it) before anything is stored, its
 * name, rarity, slot and where it came from, and Equip or Remove.
 *
 * @param look the titan as it looks now, its species form and trim; it is drawn in the sheet's
 *   preview gear rather than its own.
 */
@Composable
internal fun PieceSheetContent(
    sheet: PieceSheet,
    titanName: String,
    look: TitanLook,
    onEvent: (InventoryEvent) -> Unit,
) {
    val entry = sheet.item
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(
            horizontal = TitanTheme.spacing.screen,
        ).padding(bottom = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!entry.owned) {
            Box(Modifier.size(UNKNOWN_ART.dp), contentAlignment = Alignment.Center) {
                PieceArt(entry, look.form, Modifier.fillMaxSize())
                Text(
                    "?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(R.string.titan_inventory_unknown),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.titan_inventory_unknown_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        val name = entry.item.label()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(SHEET_STAGE_HEIGHT.dp)
                .background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small),
        ) {
            sheet.previewHabitat?.let { TitanHabitat(habitat = it, modifier = Modifier.fillMaxSize()) }
            TitanSprite(
                activity = TitanActivity.IDLE,
                look = look.copy(gear = sheet.previewWorn),
                contentDescription = stringResource(R.string.titan_inventory_preview, titanName, name),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            listOfNotNull(
                entry.rarity?.label(),
                entry.slot?.label() ?: stringResource(R.string.titan_inventory_backdrop),
            )
                .joinToString(" · ")
                .uppercase(),
            style = TitanTheme.typography.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        (entry.item as? Gear)?.let {
            Text(it.description(), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        Text(
            originLine(entry),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val key = entry.item.key
        if (entry.active) {
            OutlinedButton(
                onClick = { onEvent(InventoryEvent.Remove(key)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = MIN_TOUCH_TARGET),
            ) { Text(stringResource(R.string.titan_inventory_remove)) }
        } else {
            val label = stringResource(
                if (entry.item is Gear) R.string.titan_inventory_equip else R.string.titan_inventory_set_backdrop,
            )
            val spoken = stringResource(R.string.titan_inventory_equip_description, name)
            Button(
                onClick = { onEvent(InventoryEvent.Equip(key)) },
                modifier = Modifier.fillMaxWidth().heightIn(
                    min = MIN_TOUCH_TARGET,
                ).semantics { contentDescription = spoken },
            ) { Text(label) }
        }
    }
}

/** "Dropped at level 12 · 14 Dec 2026", "Achievement: Ten workouts in · …", "Owned since hatching". */
@Composable
private fun originLine(entry: InventoryItem): String {
    val origin = when (val from = entry.origin) {
        ItemOrigin.FromHatch, null -> return stringResource(R.string.titan_inventory_hatch)

        is ItemOrigin.Level -> stringResource(R.string.titan_inventory_level, from.level)

        is ItemOrigin.Achievement -> stringResource(
            R.string.titan_inventory_achievement,
            achievementName(from.achievementId),
        )

        ItemOrigin.Earned -> stringResource(R.string.titan_inventory_earned)
    }
    val at = entry.acquiredAt ?: return origin
    return stringResource(R.string.titan_inventory_origin_dated, origin, formatSessionDate(at))
}

/**
 * The milestone's name. The progression feature owns these words; the inventory carries its own
 * copy rather than depend on that feature, and names an id it does not know generically.
 */
@Composable
private fun achievementName(id: String): String =
    stringResource(
        when (id) {
            "first_session" -> R.string.titan_achievement_first_session
            "ten_sessions" -> R.string.titan_achievement_ten_sessions
            "hundred_sessions" -> R.string.titan_achievement_hundred_sessions
            "four_week_streak" -> R.string.titan_achievement_four_week_streak
            "twelve_week_streak" -> R.string.titan_achievement_twelve_week_streak
            "first_record" -> R.string.titan_achievement_first_record
            else -> R.string.titan_achievement_unknown
        },
    )

// ─── Food ────────────────────────────────────────────────────────────────────────────────────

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
    val faint = entry.count == 0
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
                        if (faint) MaterialTheme.colorScheme.surfaceContainerHighest else colors.container,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    TitanIcons.food(entry.food.id),
                    contentDescription = null,
                    tint = if (faint) ink else colors.content,
                    modifier = Modifier.size(20.dp),
                )
            }
            // The name and its line are one node, read as the name and the spoken line.
            val line = listOf(name, spoken).joinToString(stringResource(UiR.string.spoken_separator))
            Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = line }) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = ink)
                Text(
                    detail.uppercase(),
                    style = TitanTheme.typography.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Hidden rather than disabled at full fuel: there is nothing to do, not something refused.
            if (entry.count > 0 && fuel < TitanFuel.MAX) {
                val description = stringResource(R.string.titan_feed_description, name)
                OutlinedButton(
                    onClick = { onEvent(InventoryEvent.Feed(entry.food.id)) },
                    modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET).semantics { contentDescription = description },
                ) { Text(stringResource(R.string.titan_feed).uppercase(), style = TitanTheme.typography.eyebrow) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The slots drawn left of the titan, top to bottom, and right of it. */
private val LEFT_SLOTS = listOf(GearSlot.HEAD, GearSlot.EYES, GearSlot.NECK)
private val RIGHT_SLOTS = listOf(GearSlot.BACK, GearSlot.HANDS)

/** The outline an empty slot shows: the slot's first hatch piece, or its first piece, as its icon. */
private val SLOT_ICON: Map<GearSlot, Gear> =
    GearSlot.entries.associateWith { slot -> Gear.entries.first { it.slot == slot } }

private const val COLUMNS = 4
private const val STAGE_HEIGHT = 200
private const val SHEET_STAGE_HEIGHT = 160
private const val SLOT_SIZE = 52
private const val SLOT_ART = 40
private const val SWAP_MILLIS = 220
private const val SWAP_SCALE = 0.6f
private const val MARK_SIZE = 16
private const val NEW_DOT = 8
private const val ART_RATIO = 1.4f
private const val UNKNOWN_ART = 96
private const val ROW_HEIGHT = 64
private const val ICON_CIRCLE = 36
