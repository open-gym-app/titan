package com.titan.feature.titan.tab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.HabitatEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanBout
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TitanTabRow
import com.titan.core.ui.component.titan.TitanEffectChip
import com.titan.core.ui.component.titan.TitanFuelRow
import com.titan.core.ui.component.titan.TitanHabitat
import com.titan.core.ui.component.titan.TitanIcons
import com.titan.core.ui.component.titan.TitanItemState
import com.titan.core.ui.component.titan.TitanItemTile
import com.titan.core.ui.component.titan.TitanLean
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.foodLabel
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.needLabel
import com.titan.core.ui.component.titan.titanName
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.core.ui.theme.fuel
import com.titan.feature.titan.R
import kotlin.math.roundToInt
import com.titan.core.ui.R as UiR

@Composable
fun TitanTabRoute(
    onOpenInventory: (item: String?) -> Unit,
    onOpenRoster: () -> Unit,
    viewModel: TitanTabViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TitanTabScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenInventory = onOpenInventory,
        onOpenRoster = onOpenRoster,
    )
}

/**
 * The Titan tab (canvas *Titan tab*): the stage, with what the titan is doing and since when; its
 * fuel; what it did before; its supplies. The titan lives on its own — the user feeds it and
 * dresses it, and never picks what it does. With no titan yet, what a titan is and the eggs
 * waiting to hatch.
 */
@Composable
fun TitanTabScreen(
    state: TitanTabUiState,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: (item: String?) -> Unit,
    onOpenRoster: () -> Unit = {},
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        when (state) {
            TitanTabUiState.Loading -> Box(Modifier.fillMaxSize())
            is TitanTabUiState.NoTitan -> NoTitan(state, onEvent)
            is TitanTabUiState.Titan -> TitanHome(state, onEvent, onOpenInventory, onOpenRoster)
        }
    }
}

@Composable
private fun TitanHome(
    state: TitanTabUiState.Titan,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: (item: String?) -> Unit,
    onOpenRoster: () -> Unit,
) {
    val name = titanName(state.name, state.speciesId, state.form)
    // Under the opaque reveal the page is out of sight, so a screen reader must not reach it either.
    val covered = if (state.drops.isEmpty()) Modifier else Modifier.clearAndSetSemantics { }
    BoxWithConstraints(modifier = Modifier.fillMaxSize().then(covered)) {
        if (maxHeight < PINNED_STAGE_MIN_WINDOW.dp) {
            // A window this short (split screen) would leave the supplies a sliver to scroll in
            // under a pinned stage, or none at all, so the stage scrolls away with the page.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = TitanTheme.spacing.screen)
                    .padding(vertical = TitanTheme.spacing.section),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
            ) {
                StageCard(
                    state,
                    name,
                    onRename = { onEvent(TitanTabEvent.StartRename) },
                    onOpenRoster = onOpenRoster,
                    spriteModifier = Modifier.height(STAGE_HEIGHT.dp),
                )
                PageSections(state, name, onEvent, onOpenInventory)
            }
        } else {
            PinnedStageHome(state, name, onEvent, onOpenInventory, onOpenRoster)
        }
    }
    // Over everything on the tab, the oldest drop not yet revealed; the next plays once it is seen.
    state.drops.firstOrNull()?.let { drop ->
        key(drop.eventKey) {
            DropReveal(
                drop = drop,
                look = state.look,
                habitat = state.habitat,
                waiting = state.drops.size,
                onSeen = { onEvent(TitanTabEvent.DropSeen(drop.eventKey)) },
                onSeeInInventory = {
                    onEvent(TitanTabEvent.DropSeen(drop.eventKey))
                    onOpenInventory(drop.itemKey)
                },
                onSkipAll = { onEvent(TitanTabEvent.DropsSkipped(state.drops.map { it.eventKey })) },
            )
        }
    }
    state.rename?.let { RenameDialog(it, name, onEvent) }
    state.offer?.let { OfferDialog(it, onEvent) }
    state.evolution?.let { form ->
        EvolutionDialog(state.name, state.speciesId, state.evolvedFrom, form, state.look) {
            onEvent(TitanTabEvent.SeeEvolution(form))
        }
    }
}

@Composable
private fun PinnedStageHome(
    state: TitanTabUiState.Titan,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: (item: String?) -> Unit,
    onOpenRoster: () -> Unit,
) {
    val range = with(LocalDensity.current) { (STAGE_HEIGHT - STAGE_HEIGHT_PINNED).dp.toPx() }
    val collapsed = rememberSaveable { mutableFloatStateOf(0f) }
    val collapse = remember(collapsed, range) { StageCollapse(collapsed, range) }
    // The stage stays put and everything else scrolls under it: wearing a piece of gear or
    // feeding from the supplies at the bottom shows on the titan without scrolling back up. It
    // shrinks as the page is dragged up, so the supplies keep most of the screen.
    Column(modifier = Modifier.fillMaxSize().nestedScroll(collapse)) {
        StageCard(
            state,
            name,
            onRename = { onEvent(TitanTabEvent.StartRename) },
            onOpenRoster = onOpenRoster,
            spriteModifier = Modifier.collapsingHeight(collapsed = { collapsed.floatValue }),
            modifier = Modifier
                .padding(horizontal = TitanTheme.spacing.screen)
                .padding(top = TitanTheme.spacing.section, bottom = TitanTheme.spacing.md),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TitanTheme.spacing.screen)
                .padding(top = TitanTheme.spacing.md, bottom = TitanTheme.spacing.section),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            PageSections(state, name, onEvent, onOpenInventory)
        }
    }
}

/** Everything under the stage, the same in both layouts. */
@Composable
private fun ColumnScope.PageSections(
    state: TitanTabUiState.Titan,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: (item: String?) -> Unit,
) {
    state.lean?.let { lean ->
        TitanCard { TitanLean(lean, modifier = Modifier.padding(TitanTheme.spacing.card)) }
    }
    Fuel(state)
    if (state.recent.isNotEmpty()) Recent(state)
    Supplies(state, name, onEvent, onOpenInventory)
    if (state.eggs.isNotEmpty()) Eggs(state, onEvent)
}

/**
 * Shrinks the stage before the page scrolls up and grows it back once the page is at its top, as
 * a collapsing app bar does. Each pixel of a drag goes to one or the other, so the supplies move
 * with the finger; driving the stage from the page's own scroll would move them twice as far,
 * because the page's top edge would rise under them as they scrolled.
 */
private class StageCollapse(
    private val collapsed: MutableFloatState,
    private val range: Float,
) : NestedScrollConnection {
    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (available.y < 0f) take(available.y) else Offset.Zero

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (available.y > 0f) take(available.y) else Offset.Zero

    /** Collapses by as much of [dy] (negative is up) as the stage has room for, and returns it. */
    private fun take(dy: Float): Offset {
        val before = collapsed.floatValue
        collapsed.floatValue = (before - dy).coerceIn(0f, range)
        return Offset(0f, before - collapsed.floatValue)
    }
}

@Composable
private fun StageCard(
    state: TitanTabUiState.Titan,
    name: String,
    onRename: () -> Unit,
    onOpenRoster: () -> Unit,
    spriteModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val status = stringResource(state.activity.status())
    val noteLine = stringResource(
        UiR.string.badge_with_qualifier,
        stringResource(state.activity.note(state.fuel)),
        stringResource(R.string.titan_since, formatTimeOfDay(state.since)),
    )
    TitanCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            // The tab's name is the app bar's; the card leads with the titan's, so renaming ends
            // the row that names it, after the power reading. The heading speaks a sentence
            // rather than the drawn eyebrow, because "LVL" read aloud is three letters.
            val spokenHeader = stringResource(R.string.titan_header_description, name, state.level)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.titan_header, name, state.level).uppercase(),
                    style = TitanTheme.typography.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = spokenHeader
                        heading()
                    },
                )
                Text(
                    stringResource(R.string.titan_power, state.power).uppercase(),
                    style = TitanTheme.typography.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onRename) {
                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.titan_rename, name))
                }
                // The way to the roster, where another titan is made active or one is let go.
                val rosterDescription =
                    pluralStringResource(R.plurals.titan_roster_open_description, state.titans, state.titans)
                IconButton(onClick = onOpenRoster) {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = rosterDescription)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(spriteModifier)
                    // Clipped: the habitat's floor runs a sprite pixel past the right edge and is
                    // drawn square, so unclipped it would spill into the card's padding and over
                    // the rounded corners.
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                // Behind the titan, sized to the same box so its floor meets the sprite's feet.
                state.habitat?.let { TitanHabitat(habitat = it, modifier = Modifier.fillMaxSize()) }
                TitanSprite(
                    activity = state.activity,
                    look = state.look,
                    contentDescription = stringResource(R.string.titan_stage_description, name, status),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(status, style = MaterialTheme.typography.titleMedium)
                    Text(
                        noteLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.lastEffect?.takeIf { it.change > 0 }?.let { TitanEffectChip(it.change) }
            }
        }
    }
}

@Composable
private fun Fuel(state: TitanTabUiState.Titan) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(UiR.string.titan_vital_fuel))
        TitanCard {
            TitanFuelRow(
                state.fuel,
                low = state.hungry,
                modifier = Modifier.padding(horizontal = TitanTheme.spacing.card),
            )
        }
    }
}

/** What the titan did before what it is doing now, newest first: the life it lived unwatched. */
@Composable
private fun Recent(state: TitanTabUiState.Titan) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(R.string.titan_recent))
        TitanCard {
            Column(modifier = Modifier.padding(horizontal = TitanTheme.spacing.card)) {
                state.recent.forEachIndexed { index, bout ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    BoutRow(bout)
                }
            }
        }
    }
}

@Composable
private fun BoutRow(bout: TitanBout) {
    val name = bout.activity.label()
    val from = formatTimeOfDay(bout.startedAt)
    val to = formatTimeOfDay(bout.endedAt)
    val spoken = stringResource(R.string.titan_bout_description, name, from, to)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TOUCH_TARGET)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        Icon(
            TitanIcons.of(bout.activity),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.titan_bout_span, from, to),
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Supplies(
    state: TitanTabUiState.Titan,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: (item: String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(R.string.titan_supplies)) {
            TextButton(onClick = { onOpenInventory(null) }, modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET)) {
                Text(stringResource(R.string.titan_inventory).uppercase(), style = TitanTheme.typography.eyebrow)
            }
        }
        TitanTabRow(
            labels = listOf(
                R.string.titan_tab_food,
                R.string.titan_tab_gear,
                R.string.titan_tab_habitat,
            ).map { stringResource(it) },
            selectedIndex = state.tab.ordinal,
            onSelect = { onEvent(TitanTabEvent.SelectTab(SuppliesTab.entries[it])) },
        )
        when (state.tab) {
            SuppliesTab.FOOD -> Tiles(state.pantry.map { entry -> { modifier -> FoodTile(entry, onEvent, modifier) } })

            // One piece worn per slot: the pieces are grouped under the slot they share.
            SuppliesTab.GEAR -> state.gear.groupBy { it.gear.slot }.forEach { (slot, pieces) ->
                Text(
                    slot.label().uppercase(),
                    style = TitanTheme.typography.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                Tiles(pieces.map { entry -> { modifier -> GearTile(entry, onEvent, modifier) } })
            }

            SuppliesTab.HABITAT -> Tiles(
                state.habitats.map { entry -> { modifier -> HabitatTile(entry, onEvent, modifier) } },
            )
        }
        Text(
            when (state.tab) {
                SuppliesTab.FOOD -> stringResource(R.string.titan_hint_food, name)
                SuppliesTab.GEAR -> stringResource(R.string.titan_hint_gear, name)
                SuppliesTab.HABITAT -> stringResource(R.string.titan_hint_habitat, name)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** [tiles] in rows of [COLUMNS_SUPPLIES], the last row padded so every tile keeps its width. */
@Composable
private fun Tiles(tiles: List<@Composable (Modifier) -> Unit>) {
    tiles.chunked(COLUMNS_SUPPLIES).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            row.forEach { tile -> tile(Modifier.weight(1f)) }
            repeat(COLUMNS_SUPPLIES - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun FoodTile(
    entry: PantryEntry,
    onEvent: (TitanTabEvent) -> Unit,
    modifier: Modifier,
) {
    val fuel = TitanTheme.fuel
    TitanItemTile(
        icon = TitanIcons.food(entry.food.id),
        name = foodLabel(entry.food.id),
        detail = "×${entry.count}",
        spokenDetail = pluralStringResource(R.plurals.titan_food_left, entry.count, entry.count),
        state = when {
            entry.count == 0 -> TitanItemState.EMPTY
            entry.isNew -> TitanItemState.NEW
            else -> TitanItemState.STOCKED
        },
        container = fuel.container,
        content = fuel.content,
        onClick = { if (entry.count > 0) onEvent(TitanTabEvent.Feed(entry.food.id)) },
        modifier = modifier,
    )
}

@Composable
private fun GearTile(
    entry: GearEntry,
    onEvent: (TitanTabEvent) -> Unit,
    modifier: Modifier,
) {
    // Owned or worn, a piece says where it goes; the tile adds a WORN badge and speaks it after
    // the slot ("Crown, Head, Worn"), so being worn never hides the slot. Not owned, how it is found.
    val detail = if (entry.owned || entry.worn) entry.gear.slot.label() else entry.gear.condition.needLabel()
    TitanItemTile(
        icon = TitanIcons.of(entry.gear),
        name = entry.gear.label(),
        detail = detail,
        spokenDetail = detail,
        state = when {
            entry.worn -> TitanItemState.WORN
            entry.owned -> TitanItemState.STOCKED
            else -> TitanItemState.EMPTY
        },
        container = MaterialTheme.colorScheme.surfaceContainerHighest,
        content = MaterialTheme.colorScheme.onSurface,
        // Worn but not owned — left on by a restore — it can still come off.
        onClick = { if (entry.owned || entry.worn) onEvent(TitanTabEvent.ToggleGear(entry.gear.key)) },
        modifier = modifier,
    )
}

@Composable
private fun HabitatTile(
    entry: HabitatEntry,
    onEvent: (TitanTabEvent) -> Unit,
    modifier: Modifier,
) {
    val detail = when {
        entry.shown -> stringResource(UiR.string.titan_item_shown)
        entry.owned -> stringResource(R.string.titan_habitat_show)
        else -> entry.habitat.condition.needLabel()
    }
    TitanItemTile(
        icon = TitanIcons.of(entry.habitat),
        name = entry.habitat.label(),
        detail = detail,
        spokenDetail = detail,
        state = when {
            entry.shown -> TitanItemState.SHOWN
            entry.owned -> TitanItemState.STOCKED
            else -> TitanItemState.EMPTY
        },
        container = MaterialTheme.colorScheme.surfaceContainerHighest,
        content = MaterialTheme.colorScheme.onSurface,
        // Shown but not owned — restored — it can still be cleared.
        onClick = { if (entry.owned || entry.shown) onEvent(TitanTabEvent.ToggleBackdrop(entry.habitat.key)) },
        modifier = modifier,
    )
}

/** The eggs still waiting, under a titan: each one a chance at a rarer one, kept or not. */
@Composable
private fun Eggs(
    state: TitanTabUiState.Titan,
    onEvent: (TitanTabEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(R.string.titan_eggs))
        state.eggs.forEach { egg ->
            EggRow(
                egg,
                enabled = !state.hatching && state.offer == null,
                onHatch = { onEvent(TitanTabEvent.Hatch(egg.id)) },
            )
        }
        Text(
            stringResource(R.string.titan_eggs_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoTitan(
    state: TitanTabUiState.NoTitan,
    onEvent: (TitanTabEvent) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TitanTheme.spacing.screen)
            .padding(vertical = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        EmptyState(
            title = stringResource(R.string.titan_none_title),
            description = stringResource(R.string.titan_none_body),
        )
        if (state.eggs.isNotEmpty()) {
            SectionHeading(stringResource(R.string.titan_eggs))
            state.eggs.forEach { egg ->
                EggRow(
                    egg,
                    enabled = !state.hatching,
                    onHatch = { onEvent(TitanTabEvent.Hatch(egg.id)) },
                )
            }
        }
    }
}

@Composable
private fun EggRow(
    egg: CollectedItem,
    enabled: Boolean,
    onHatch: () -> Unit,
) {
    val found = formatSessionDate(egg.acquiredAt.toEpochMilli())
    TitanCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.card),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Icon(TitanIcons.food("eggs"), contentDescription = null, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.titan_egg), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.titan_egg_found, found),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Named by its egg: with two eggs waiting, two buttons that both say "Hatch" are
            // indistinguishable to a screen reader.
            val hatchDescription = stringResource(R.string.titan_hatch_description, found)
            Button(
                onClick = onHatch,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = hatchDescription },
            ) { Text(stringResource(R.string.titan_hatch)) }
        }
    }
}

internal fun TitanActivity.status(): Int =
    when (this) {
        TitanActivity.REST -> R.string.titan_status_rest
        TitanActivity.IDLE -> R.string.titan_status_idle
        TitanActivity.WALK -> R.string.titan_status_walk
        TitanActivity.SWIM -> R.string.titan_status_swim
        TitanActivity.TRAIN -> R.string.titan_status_train
        TitanActivity.RUN -> R.string.titan_status_run
        TitanActivity.EAT -> R.string.titan_status_eat
    }

/** The line under the status. An empty titan's rest says why it rests, and what ends it. */
private fun TitanActivity.note(fuel: Int): Int =
    when (this) {
        TitanActivity.REST -> if (fuel == 0) R.string.titan_note_rest_empty else R.string.titan_note_rest
        TitanActivity.IDLE -> R.string.titan_note_idle
        TitanActivity.WALK -> R.string.titan_note_walk
        TitanActivity.SWIM -> R.string.titan_note_swim
        TitanActivity.TRAIN -> R.string.titan_note_train
        TitanActivity.RUN -> R.string.titan_note_run
        TitanActivity.EAT -> R.string.titan_note_eat
    }

/**
 * Draws at [STAGE_HEIGHT] less the pixels [collapsed], down to [STAGE_HEIGHT_PINNED], and never
 * taller than its parent allows. The collapse is read while laying out, not while composing, so
 * a fling does not recompose the tab on every frame.
 */
private fun Modifier.collapsingHeight(collapsed: () -> Float): Modifier =
    layout { measurable, constraints ->
        val height = (STAGE_HEIGHT.dp.roundToPx() - collapsed().roundToInt())
            .coerceIn(STAGE_HEIGHT_PINNED.dp.roundToPx(), STAGE_HEIGHT.dp.roundToPx())
            .let(constraints::constrainHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, height) { placeable.place(0, 0) }
    }

private const val STAGE_HEIGHT = 190

/** Tall enough to tell a headband from a crown at a whole-pixel scale. */
private const val STAGE_HEIGHT_PINNED = 96

/** The shortest tab that pins the stage: below it the supplies would have too little room to scroll. */
private const val PINNED_STAGE_MIN_WINDOW = 400
private const val COLUMNS_SUPPLIES = 4
