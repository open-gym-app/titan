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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanPlace
import com.titan.core.domain.model.TitanVital
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TitanDialog
import com.titan.core.ui.component.TitanTabRow
import com.titan.core.ui.component.label
import com.titan.core.ui.component.titan.TitanActivityOption
import com.titan.core.ui.component.titan.TitanEffectChip
import com.titan.core.ui.component.titan.TitanHabitat
import com.titan.core.ui.component.titan.TitanIcons
import com.titan.core.ui.component.titan.TitanItemState
import com.titan.core.ui.component.titan.TitanItemTile
import com.titan.core.ui.component.titan.TitanOptionState
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.TitanVitalRow
import com.titan.core.ui.component.titan.foodLabel
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.needLabel
import com.titan.core.ui.component.titan.petSpeciesLabel
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.core.ui.theme.vital
import com.titan.feature.titan.R
import kotlin.math.roundToInt
import com.titan.core.ui.R as UiR

@Composable
fun TitanTabRoute(
    onOpenInventory: () -> Unit,
    onOpenSpar: () -> Unit,
    viewModel: TitanTabViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TitanTabScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenInventory = onOpenInventory,
        onOpenSpar = onOpenSpar,
    )
}

/**
 * The Titan tab (canvas *Titan tab*): stage card, "What next", vitals, supplies. With no
 * titan yet, what a titan is and the eggs waiting to hatch.
 */
@Composable
fun TitanTabScreen(
    state: TitanTabUiState,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSpar: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        when (state) {
            TitanTabUiState.Loading -> Box(Modifier.fillMaxSize())
            is TitanTabUiState.NoTitan -> NoTitan(state, onEvent)
            is TitanTabUiState.Titan -> TitanHome(state, onEvent, onOpenInventory, onOpenSpar)
        }
    }
}

@Composable
private fun TitanHome(
    state: TitanTabUiState.Titan,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSpar: () -> Unit,
) {
    val name = state.name ?: petSpeciesLabel(state.speciesId)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                    spriteModifier = Modifier.height(STAGE_HEIGHT.dp),
                )
                PageSections(state, name, onEvent, onOpenInventory, onOpenSpar)
            }
        } else {
            PinnedStageHome(state, name, onEvent, onOpenInventory, onOpenSpar)
        }
    }
    state.rename?.let { RenameDialog(it, name, onEvent) }
    state.choice?.let { KeepDialog(it, onEvent) }
    if (state.releasing) ReleaseDialog(name, onEvent)
}

@Composable
private fun PinnedStageHome(
    state: TitanTabUiState.Titan,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSpar: () -> Unit,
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
            PageSections(state, name, onEvent, onOpenInventory, onOpenSpar)
        }
    }
}

/** Everything under the stage, the same in both layouts. */
@Composable
private fun ColumnScope.PageSections(
    state: TitanTabUiState.Titan,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSpar: () -> Unit,
) {
    WhatNext(state, onEvent, onOpenSpar)
    Vitals(state)
    Supplies(state, name, onEvent, onOpenInventory)
    if (state.eggs.isNotEmpty()) Eggs(state, onEvent)
    // Last on the page and quiet: letting a titan go is rare, and never a tap away by accident.
    TextButton(
        onClick = { onEvent(TitanTabEvent.StartRelease) },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = MIN_TOUCH_TARGET),
    ) { Text(stringResource(R.string.titan_release, name)) }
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
    spriteModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val status = stringResource(state.activity.status())
    val note = stringResource(state.activity.note())
    val noteLine = state.minutesLeft?.let {
        stringResource(
            UiR.string.badge_with_qualifier,
            note,
            pluralStringResource(UiR.plurals.titan_minutes_left, it, it),
        )
    } ?: note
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
                state.place?.let { TitanHabitat(place = it, modifier = Modifier.fillMaxSize()) }
                TitanSprite(
                    activity = state.activity,
                    head = state.head,
                    face = state.face,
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
                state.lastEffect?.let { effect ->
                    effect.moved.firstOrNull { it == TitanVital.FUEL }?.let { TitanEffectChip(it, effect.change(it)) }
                }
            }
        }
    }
}

@Composable
private fun WhatNext(
    state: TitanTabUiState.Titan,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenSpar: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(R.string.titan_what_next))
        WHAT_NEXT.chunked(COLUMNS_WHAT_NEXT).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                row.forEach { activity ->
                    val optionState = when {
                        activity == state.activity -> TitanOptionState.Now
                        activity.energyCost > state.vitals.energy -> TitanOptionState.Unaffordable(activity.energyCost)
                        else -> TitanOptionState.Available(activity.energyCost)
                    }
                    TitanActivityOption(
                        activity = activity,
                        state = optionState,
                        onClick = {
                            if (activity == TitanActivity.SPAR) {
                                onOpenSpar()
                            } else {
                                onEvent(
                                    TitanTabEvent.Choose(activity),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Vitals(state: TitanTabUiState.Titan) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(R.string.titan_vitals))
        TitanCard {
            Column(modifier = Modifier.padding(horizontal = TitanTheme.spacing.card)) {
                TitanVital.entries.forEachIndexed { index, vital ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TitanVitalRow(vital, state.vitals[vital], alert = state.alert == vital)
                }
            }
        }
    }
}

@Composable
private fun Supplies(
    state: TitanTabUiState.Titan,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
    onOpenInventory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
        SectionHeading(stringResource(R.string.titan_supplies)) {
            TextButton(onClick = onOpenInventory, modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET)) {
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
        val tiles: List<@Composable (Modifier) -> Unit> = when (state.tab) {
            SuppliesTab.FOOD -> state.pantry.map { entry -> { modifier -> FoodTile(entry, onEvent, modifier) } }

            SuppliesTab.GEAR -> state.gear.map { entry -> { modifier -> GearTile(entry, onEvent, modifier) } }

            SuppliesTab.HABITAT -> state.places.map { (place, owned) ->
                { modifier -> PlaceTile(place, owned, home = place == state.home, onEvent, modifier) }
            }
        }
        tiles.chunked(COLUMNS_SUPPLIES).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                row.forEach { tile -> tile(Modifier.weight(1f)) }
                repeat(COLUMNS_SUPPLIES - row.size) { Box(Modifier.weight(1f)) }
            }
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

@Composable
private fun FoodTile(
    entry: PantryEntry,
    onEvent: (TitanTabEvent) -> Unit,
    modifier: Modifier,
) {
    val fuel = TitanTheme.vital(TitanVital.FUEL)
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
    val detail = when {
        entry.worn -> stringResource(UiR.string.titan_item_worn)
        entry.owned -> stringResource(R.string.titan_gear_wear)
        else -> entry.gear.condition.needLabel()
    }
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
        onClick = { if (entry.owned) onEvent(TitanTabEvent.ToggleGear(entry.gear.key)) },
        modifier = modifier,
    )
}

@Composable
private fun PlaceTile(
    place: TitanPlace,
    owned: Boolean,
    home: Boolean,
    onEvent: (TitanTabEvent) -> Unit,
    modifier: Modifier,
) {
    val energy = TitanTheme.vital(TitanVital.ENERGY)
    val detail = when {
        home -> stringResource(R.string.titan_place_home)
        owned -> stringResource(R.string.titan_place_move_in)
        else -> place.condition.needLabel()
    }
    TitanItemTile(
        icon = TitanIcons.of(place),
        name = place.label(),
        detail = detail,
        spokenDetail = detail,
        state = when {
            home -> TitanItemState.CHOSEN
            owned -> TitanItemState.STOCKED
            else -> TitanItemState.EMPTY
        },
        container = energy.container,
        content = energy.content,
        // The home is always tappable, so a restored home the user does not own can still be left.
        onClick = { if (owned || home) onEvent(TitanTabEvent.ToggleHome(place.key)) },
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
                enabled = !state.hatching && state.choice == null,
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

/**
 * The choice a hatch beside a titan asks for: the two side by side, one kept and one released.
 *
 * It cannot be dismissed. Two titans and one place is a question the tab cannot draw around, and
 * a choice put off would come straight back: it is read from the store, not from this dialog.
 */
@Composable
private fun KeepDialog(
    choice: TitanTabUiState.KeepChoice,
    onEvent: (TitanTabEvent) -> Unit,
) {
    val current = choice.current.name ?: petSpeciesLabel(choice.current.speciesId)
    val newcomer = choice.newcomer.name ?: petSpeciesLabel(choice.newcomer.speciesId)
    TitanDialog(
        onDismissRequest = {},
        confirmButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.Keep(keep = choice.newcomer.petId, release = choice.current.petId)) },
            ) { Text(stringResource(R.string.titan_choice_keep, newcomer)) }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.Keep(keep = choice.current.petId, release = choice.newcomer.petId)) },
            ) { Text(stringResource(R.string.titan_choice_keep, current)) }
        },
        title = { Text(stringResource(R.string.titan_choice_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                    ChoiceCard(choice.current, current, R.string.titan_choice_current, Modifier.weight(1f))
                    ChoiceCard(choice.newcomer, newcomer, R.string.titan_choice_new, Modifier.weight(1f))
                }
                Text(
                    stringResource(R.string.titan_choice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun ChoiceCard(
    titan: TitanTabUiState.TitanCard,
    name: String,
    tag: Int,
    modifier: Modifier,
) {
    val rarity = PetSpeciesCatalogue.byId(titan.speciesId)?.rarity.label()
    val detail = stringResource(R.string.titan_choice_detail, rarity, titan.level)
    // One node, read as the tag, the name and the band, so each half of the choice is heard whole.
    val tagText = stringResource(tag)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            tagText.uppercase(),
            style = TitanTheme.typography.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TitanSprite(
            activity = TitanActivity.IDLE,
            head = titan.head,
            face = titan.face,
            contentDescription = null,
            still = true,
            modifier = Modifier.fillMaxWidth().height(CHOICE_SPRITE_HEIGHT.dp),
        )
        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReleaseDialog(
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
) {
    TitanDialog(
        onDismissRequest = { onEvent(TitanTabEvent.CancelRelease) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.ConfirmRelease) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.titan_release_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(TitanTabEvent.CancelRelease) }) {
                Text(stringResource(R.string.titan_release_cancel))
            }
        },
        title = { Text(stringResource(R.string.titan_release_title, name)) },
        text = { Text(stringResource(R.string.titan_release_body, name)) },
    )
}

@Composable
private fun RenameDialog(
    rename: TitanTabUiState.RenameState,
    name: String,
    onEvent: (TitanTabEvent) -> Unit,
) {
    val error = when (rename.refusal) {
        PetNicknameResult.TooLong -> stringResource(R.string.titan_rename_too_long)
        PetNicknameResult.ControlCharacters -> stringResource(R.string.titan_rename_control)
        else -> null
    }
    TitanDialog(
        onDismissRequest = { onEvent(TitanTabEvent.CancelRename) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.SaveRename) },
            ) { Text(stringResource(R.string.titan_rename_save)) }
        },
        dismissButton = {
            TextButton(
                onClick = { onEvent(TitanTabEvent.CancelRename) },
            ) { Text(stringResource(R.string.titan_rename_cancel)) }
        },
        title = { Text(stringResource(R.string.titan_rename_title, name)) },
        text = {
            OutlinedTextField(
                value = rename.draft,
                onValueChange = { onEvent(TitanTabEvent.EditRename(it)) },
                label = { Text(stringResource(R.string.titan_rename_field)) },
                singleLine = true,
                isError = error != null,
                supportingText = { Text(error ?: stringResource(R.string.titan_rename_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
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
        TitanActivity.IDLE -> R.string.titan_status_idle
        TitanActivity.WALK -> R.string.titan_status_walk
        TitanActivity.RUN -> R.string.titan_status_run
        TitanActivity.SWIM -> R.string.titan_status_swim
        TitanActivity.TRAIN -> R.string.titan_status_train
        TitanActivity.SPAR -> R.string.titan_status_spar
        TitanActivity.REST -> R.string.titan_status_rest
        TitanActivity.EAT -> R.string.titan_status_eat
    }

private fun TitanActivity.note(): Int =
    when (this) {
        TitanActivity.IDLE -> R.string.titan_note_idle
        TitanActivity.WALK -> R.string.titan_note_walk
        TitanActivity.RUN -> R.string.titan_note_run
        TitanActivity.SWIM -> R.string.titan_note_swim
        TitanActivity.TRAIN -> R.string.titan_note_train
        TitanActivity.SPAR -> R.string.titan_note_spar
        TitanActivity.REST -> R.string.titan_note_rest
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
private const val CHOICE_SPRITE_HEIGHT = 72

/** Tall enough to tell a headband from a crown at a whole-pixel scale. */
private const val STAGE_HEIGHT_PINNED = 96

/** The shortest tab that pins the stage: below it the supplies would have too little room to scroll. */
private const val PINNED_STAGE_MIN_WINDOW = 400
private const val COLUMNS_WHAT_NEXT = 3
private const val COLUMNS_SUPPLIES = 4
