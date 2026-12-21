package com.titan.core.ui.component.titan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanFuel
import com.titan.core.ui.R
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.core.ui.theme.fuel

/*
 * The three small pieces the titan's screens are built from (canvas *04 Components*): the fuel
 * row, the item tile and the effect chip. Stateless and hoisted, like every
 * shared component; each is one node to a screen reader, with its state in what it says.
 */

// ─── Fuel row ───────────────────────────────────────────────────────────────────────────

/**
 * The titan's fuel: its icon on fuel's container, its name, `62 / 100`, and a bar.
 *
 * When the titan is hungry ([low]: under `TitanFuel.LOW_BELOW`) the value reads `LOW · 22 / 100`
 * and the bar turns to the accent. The word is there as well as the colour, so the alert never
 * depends on colour alone. The bar counts up over 600 ms; with reduced motion it is drawn at its
 * value.
 */
@Composable
fun TitanFuelRow(
    value: Int,
    low: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TitanTheme.fuel
    val name = stringResource(R.string.titan_vital_fuel)
    val figure = stringResource(R.string.titan_vital_value, value, TitanFuel.MAX)
    val shown = if (low) {
        stringResource(
            R.string.badge_with_qualifier,
            stringResource(R.string.titan_vital_low),
            figure,
        )
    } else {
        figure
    }
    val spoken = if (low) {
        stringResource(R.string.titan_vital_low_description, name, value, TitanFuel.MAX)
    } else {
        stringResource(R.string.titan_vital_description, name, value, TitanFuel.MAX)
    }
    val accent = MaterialTheme.colorScheme.primary
    val reducedMotion = LocalReducedMotion.current
    val fill = remember { Animatable(if (reducedMotion) value.toFloat() else 0f) }
    LaunchedEffect(value, reducedMotion) {
        if (reducedMotion) fill.snapTo(value.toFloat()) else fill.animateTo(value.toFloat(), tween(BAR_COUNT_MILLIS))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = spoken
                progressBarRangeInfo = ProgressBarRangeInfo(fill.value, 0f..TitanFuel.MAX.toFloat())
            }
            .padding(vertical = TitanTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Box(
                modifier = Modifier.size(FUEL_ICON_CIRCLE).background(colors.container, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    TitanIcons.fuel,
                    contentDescription = null,
                    tint = colors.content,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                shown.uppercase(),
                style = TitanTheme.typography.numericSmall,
                color = if (low) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { fill.value / TitanFuel.MAX },
            modifier = Modifier.fillMaxWidth().padding(start = FUEL_ICON_CIRCLE + TitanTheme.spacing.lg).height(6.dp),
            color = if (low) accent else colors.content,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

// ─── Item tile ──────────────────────────────────────────────────────────────────────────

/** What an item tile shows about the thing it stands for. */
enum class TitanItemState {

    /** Held, nothing to say about it. */
    STOCKED,

    /** A drop the user has not looked at yet: accent outline and tag. */
    NEW,

    /** On the titan: a 2 dp ink rule along the top, like the tab marker. */
    WORN,

    /** Behind the titan, as its backdrop: drawn as [WORN] is, and said as shown. */
    SHOWN,

    /** None held, or not unlocked: dashed, faint, still listed, and does nothing when tapped. */
    EMPTY,
}

/**
 * One item of the supplies grid: an icon on its container, a name, and a mono line under it
 * (`×6`, `WORN`, `LVL 20`).
 *
 * The NEW tag has a strip of its own above the icon, which every tile keeps so a row of tiles
 * lines up; laid over the icon instead, `NOUVEAU` would cover it in a quarter-width tile.
 *
 * @param spokenDetail what the mono line means, said in words ("1 left", "level 20"). When it
 *   already is the state's word, as a worn item's `WORN` line is, the word is said once.
 * @param onClick what a tap does, or null for a tile that only shows something. Either way an
 *   [TitanItemState.EMPTY] tile does nothing, and says so as a disabled button.
 */
@Composable
@Suppress("LongParameterList")
fun TitanItemTile(
    icon: ImageVector,
    name: String,
    detail: String,
    spokenDetail: String,
    state: TitanItemState,
    container: Color,
    content: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val faint = state == TitanItemState.EMPTY
    val outline = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val rule = MaterialTheme.colorScheme.onSurface
    val stateWord = when (state) {
        TitanItemState.NEW -> stringResource(R.string.titan_item_new)
        TitanItemState.WORN -> stringResource(R.string.titan_item_worn)
        TitanItemState.SHOWN -> stringResource(R.string.titan_item_shown)
        else -> null
    }?.takeUnless { it.equals(spokenDetail, ignoreCase = true) }
    val spoken = listOfNotNull(name, spokenDetail, stateWord).joinToString(stringResource(R.string.spoken_separator))
    val shape = RoundedCornerShape(6.dp)
    val action = onClick

    Box(
        modifier = modifier
            .heightIn(min = MIN_TOUCH_TARGET)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (state == TitanItemState.WORN || state == TitanItemState.SHOWN) selected = true
                if (action != null) {
                    role = Role.Button
                    if (faint) disabled()
                    onClick {
                        if (!faint) action()
                        !faint
                    }
                }
            }
            .drawWithContent {
                drawContent()
                val radius = CornerRadius(6.dp.toPx())
                when {
                    faint -> drawRoundRect(
                        outline,
                        cornerRadius = radius,
                        style = Stroke(
                            1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                        ),
                    )

                    state == TitanItemState.NEW -> drawRoundRect(
                        accent,
                        cornerRadius = radius,
                        style = Stroke(1.dp.toPx()),
                    )

                    else -> drawRoundRect(outline, cornerRadius = radius, style = Stroke(HAIRLINE_WIDTH.toPx()))
                }
                if (state == TitanItemState.WORN || state == TitanItemState.SHOWN) {
                    drawRect(
                        rule,
                        topLeft = Offset(14.dp.toPx(), 0f),
                        size = Size(size.width - 28.dp.toPx(), 2.dp.toPx()),
                    )
                }
            },
    ) {
        val body: @Composable () -> Unit = { ItemTileBody(icon, name, detail, state, container, content) }
        val color = if (faint) Color.Transparent else MaterialTheme.colorScheme.surface
        if (action != null) {
            Surface(
                onClick = action,
                enabled = !faint,
                shape = shape,
                color = color,
                modifier = Modifier.fillMaxWidth(),
                content = body,
            )
        } else {
            Surface(shape = shape, color = color, modifier = Modifier.fillMaxWidth(), content = body)
        }
    }
}

/** The tile's contents: the NEW tag's strip, the icon on its container, the name and the mono line. */
@Composable
@Suppress("LongParameterList")
private fun ItemTileBody(
    icon: ImageVector,
    name: String,
    detail: String,
    state: TitanItemState,
    container: Color,
    content: Color,
) {
    val faint = state == TitanItemState.EMPTY
    val ink = if (faint) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val tagHeight = with(LocalDensity.current) { TitanTheme.typography.eyebrow.lineHeight.toDp() }
    Column(
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 3.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(tagHeight).padding(end = 1.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            // New, or worn: a worn piece keeps its slot on the line under its name and says it is
            // on up here, so the state never takes the place of where it goes.
            val tag = when (state) {
                TitanItemState.NEW -> R.string.titan_item_new
                TitanItemState.WORN -> R.string.titan_item_worn
                else -> null
            }
            if (tag != null) {
                Text(
                    stringResource(tag).uppercase(),
                    style = TitanTheme.typography.eyebrow,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier.size(40.dp).background(
                if (faint) MaterialTheme.colorScheme.surfaceContainerHighest else container,
                CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (faint) ink else content, modifier = Modifier.size(22.dp))
        }
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(detail.uppercase(), style = TitanTheme.typography.eyebrow, color = ink, maxLines = 1)
    }
}

// ─── Effect chip ────────────────────────────────────────────────────────────────────────

/** `+40 FUEL`, in mono caps on fuel's container: what a feed just did. */
@Composable
fun TitanEffectChip(
    amount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = TitanTheme.fuel
    val name = stringResource(R.string.titan_vital_fuel)
    val spoken = stringResource(R.string.titan_effect_description, name, amount)
    Text(
        text = stringResource(R.string.titan_effect, amount, name).uppercase(),
        style = TitanTheme.typography.eyebrow,
        color = colors.content,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .background(colors.container, RoundedCornerShape(percent = 50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

private val FUEL_ICON_CIRCLE = 28.dp
private const val BAR_COUNT_MILLIS = 600

// ─── Previews ───────────────────────────────────────────────────────────────────────────

@Preview(name = "Titan components", widthDp = 360, heightDp = 720)
@Composable
fun TitanComponentsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) { ComponentCatalogue() }
}

@Preview(name = "Titan components, dark", widthDp = 360, heightDp = 720)
@Composable
fun TitanComponentsDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) { ComponentCatalogue() }
}

@Composable
private fun ComponentCatalogue() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            TitanFuelRow(value = 22, low = true)
            TitanFuelRow(value = 80, low = false)
            val fuel = TitanTheme.fuel
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                listOf(
                    Triple("steak", "×1", TitanItemState.NEW),
                    Triple("eggs", "×6", TitanItemState.STOCKED),
                    Triple("rice", "×0", TitanItemState.EMPTY),
                ).forEach { (id, detail, state) ->
                    TitanItemTile(
                        TitanIcons.food(id), foodLabel(id), detail, detail, state, fuel.container, fuel.content, {},
                        modifier = Modifier.weight(1f),
                    )
                }
                TitanItemTile(
                    TitanIcons.of(com.titan.core.domain.model.Gear.HEADBAND),
                    com.titan.core.domain.model.Gear.HEADBAND.label(),
                    com.titan.core.domain.model.GearSlot.HEAD.label(),
                    com.titan.core.domain.model.GearSlot.HEAD.label(),
                    TitanItemState.WORN,
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.colorScheme.onSurface,
                    {},
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                TitanEffectChip(amount = 40)
                Box(Modifier.width(1.dp))
            }
        }
    }
}
