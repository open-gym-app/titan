package com.titan.feature.titan.tab

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.Unlocks
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.Unlockable
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.ui.component.titan.TitanHabitat
import com.titan.core.ui.component.titan.TitanIcons
import com.titan.core.ui.component.titan.TitanLook
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.needLabel
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.R
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * The reveal of one drop, over the Titan tab: a crate shakes and opens, the piece pops out with
 * its name, its rarity and its slot, and then the titan is shown wearing it — or, for a habitat,
 * the habitat fades in behind it.
 *
 * About two and a half seconds, and skippable: a tap while it plays jumps to the end, a tap at the
 * end dismisses it, and only then is the drop [onSeen], so a reveal cut short by the app closing
 * plays again next time. With reduced motion ([LocalReducedMotion]) it opens at the end, still.
 *
 * At its end, "See in inventory" sees the drop and opens the inventory on the piece's sheet
 * ([onSeeInInventory]).
 *
 * With more than one drop [waiting], as after a history import, "Skip all" sees every one of them
 * at once ([onSkipAll]); the pieces stay marked new in the inventory.
 *
 * Each action is its own node to a screen reader: the drop read aloud, whose action ("Continue")
 * dismisses it, the "See in inventory" button, there once it shows, and "Skip all".
 *
 * @param drop the drop to reveal. One whose item this build cannot name is seen at once, unshown.
 * @param look the titan as it looks now, its species form and its gear; the new piece is drawn
 *   in place of the one in its slot.
 * @param waiting how many drops are not yet revealed, this one included.
 * @param habitat the backdrop shown now, drawn behind the titan when the drop is gear.
 */
@Composable
internal fun DropReveal(
    drop: UnseenDrop,
    look: TitanLook,
    habitat: String?,
    waiting: Int,
    onSeen: () -> Unit,
    onSeeInInventory: () -> Unit,
    onSkipAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = Unlocks.byKey(drop.itemKey)
    if (item == null) {
        LaunchedEffect(drop.eventKey) { onSeen() }
        return
    }
    val reducedMotion = LocalReducedMotion.current
    val clock = remember(drop.eventKey) { Animatable(if (reducedMotion) REVEAL_MILLIS else 0f) }
    LaunchedEffect(drop.eventKey, reducedMotion) {
        if (reducedMotion) {
            clock.snapTo(REVEAL_MILLIS)
        } else {
            clock.animateTo(REVEAL_MILLIS, tween(REVEAL_MILLIS.toInt(), easing = LinearEasing))
        }
    }
    val scope = rememberCoroutineScope()
    val name = item.label()
    val detail = detailOf(item)
    val spoken = stringResource(R.string.titan_drop_spoken, name, detail)
    val dismiss = stringResource(R.string.titan_drop_dismiss)
    val ended by remember(drop.eventKey) { derivedStateOf { clock.value >= REVEAL_MILLIS } }
    // A tap anywhere skips to the end, then dismisses. Touch only: a screen reader has the two nodes.
    val tap by rememberUpdatedState {
        if (clock.value >= REVEAL_MILLIS) onSeen() else scope.launch { clock.snapTo(REVEAL_MILLIS) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(drop.eventKey) { detectTapGestures { tap() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            // Scrolls in a window too short for it (split screen, large text), so the button stays in reach.
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(TitanTheme.spacing.screen),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                    onClick(label = dismiss) {
                        onSeen()
                        true
                    }
                },
            ) {
                Text(
                    stringResource(R.string.titan_drop_title).uppercase(),
                    style = TitanTheme.typography.eyebrow,
                    color = MaterialTheme.colorScheme.primary,
                )
                Box(modifier = Modifier.size(CRATE_SIZE.dp), contentAlignment = Alignment.Center) {
                    Crate(
                        t = { clock.value },
                        modifier = Modifier.fillMaxSize(),
                    )
                    ItemBadge(item, t = { clock.value })
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer { alpha = phase(clock.value, TEXT_FROM, TEXT_TO) },
                ) {
                    Text(name, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(
                        detail.uppercase(),
                        style = TitanTheme.typography.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Stage(item, look, habitat, t = { clock.value })
            }
            OutlinedButton(
                onClick = {
                    if (clock.value >= REVEAL_MILLIS) {
                        onSeeInInventory()
                    } else {
                        scope.launch { clock.snapTo(REVEAL_MILLIS) }
                    }
                },
                modifier = Modifier
                    .heightIn(min = MIN_TOUCH_TARGET)
                    .graphicsLayer { alpha = phase(clock.value, HINT_FROM, REVEAL_MILLIS) }
                    // Out of a screen reader's way until it shows, so its action always opens the sheet.
                    .then(if (ended) Modifier else Modifier.clearAndSetSemantics { }),
            ) { Text(stringResource(R.string.titan_drop_see_inventory)) }
            Text(
                stringResource(R.string.titan_drop_continue),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // The touch hint: a screen reader hears "Continue" on the reveal itself.
                modifier = Modifier
                    .graphicsLayer { alpha = phase(clock.value, HINT_FROM, REVEAL_MILLIS) }
                    .clearAndSetSemantics { },
            )
            if (waiting > 1) {
                TextButton(onClick = onSkipAll, modifier = Modifier.heightIn(min = MIN_TOUCH_TARGET)) {
                    Text(stringResource(R.string.titan_drop_skip_all, waiting))
                }
            }
        }
    }
}

/** "Rare drop · Back" for gear, "Epic drop · Habitat" for a habitat. */
@Composable
private fun detailOf(item: Unlockable): String {
    val where = when (item) {
        is Gear -> item.slot.label()
        else -> stringResource(R.string.titan_tab_habitat)
    }
    return stringResource(R.string.titan_drop_detail, item.condition.needLabel(), where)
}

/** The crate: shakes harder until it opens, then its lid flies up and it fades. */
@Composable
private fun Crate(
    t: () -> Float,
    modifier: Modifier,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val wood = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier.graphicsLayer {
            val now = t()
            val shaking = now < OPEN_AT
            rotationZ = if (shaking) {
                sin(
                    now / SHAKE_PERIOD * 2 * PI,
                ).toFloat() * SHAKE_DEGREES * (now / OPEN_AT)
            } else {
                0f
            }
            alpha = 1f - phase(now, FADE_FROM, FADE_TO)
        },
    ) {
        val unit = size.minDimension / CRATE_GRID
        val lid = phase(t(), OPEN_AT, LID_DONE)
        drawCrate(unit, ink, wood, lidLift = lid * LID_LIFT, lidAlpha = 1f - lid)
    }
}

/**
 * A pixel crate on a 16 x 16 grid: a body with slats, and a lid lifted by [lidLift] cells. Its
 * coordinates are the drawing, as in the sprite's own pixel art, so they are not named.
 */
@Suppress("MagicNumber")
private fun DrawScope.drawCrate(
    unit: Float,
    ink: Color,
    wood: Color,
    lidLift: Float,
    lidAlpha: Float,
) {
    fun cell(
        x: Int,
        y: Float,
        w: Int,
        h: Int,
        color: Color,
        alpha: Float = 1f,
    ) = drawRect(color, Offset(x * unit, y * unit), Size(w * unit, h * unit), alpha)

    // Body: outline, fill, two slats.
    cell(2, 7f, 12, 8, ink)
    cell(3, 8f, 10, 6, wood)
    cell(3, 10f, 10, 1, ink, alpha = SLAT_ALPHA)
    cell(3, 12f, 10, 1, ink, alpha = SLAT_ALPHA)
    // Lid.
    cell(1, 4f - lidLift, 14, 3, ink, lidAlpha)
    cell(2, 5f - lidLift, 12, 1, wood, lidAlpha)
}

/** The item, popping out of the crate: grows past its size and settles. */
@Composable
private fun ItemBadge(
    item: Unlockable,
    t: () -> Float,
) {
    Box(
        modifier = Modifier
            .size(BADGE_SIZE.dp)
            .graphicsLayer {
                val now = t()
                val grow = phase(now, POP_FROM, POP_PEAK)
                val settle = phase(now, POP_PEAK, POP_TO)
                val scale = grow * POP_OVERSHOOT - settle * (POP_OVERSHOOT - 1f)
                scaleX = scale
                scaleY = scale
                alpha = grow
                translationY = -BADGE_RISE * size.height * grow
            }
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            TitanIcons.of(item),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(ICON_SIZE.dp),
        )
    }
}

/** The titan wearing the new piece, or standing before the new habitat as it fades in. */
@Composable
private fun Stage(
    item: Unlockable,
    look: TitanLook,
    habitat: String?,
    t: () -> Float,
) {
    val gear = item as? Gear
    val worn = look.gear
    val wearing = if (gear == null) worn else worn.filter { Gear.byKey(it)?.slot != gear.slot } + gear.key
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(STAGE_HEIGHT.dp)
            .graphicsLayer { alpha = phase(t(), STAGE_FROM, STAGE_TO) },
    ) {
        val backdrop = (item as? Habitat)?.key ?: habitat
        if (backdrop != null) {
            TitanHabitat(
                habitat = backdrop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    alpha = if (item is Habitat) phase(t(), BACKDROP_FROM, BACKDROP_TO) else 1f
                },
            )
        }
        TitanSprite(
            activity = TitanActivity.IDLE,
            look = look.copy(gear = wearing),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** How far [now] is through `from..to`, from 0 before it to 1 after it. */
private fun phase(
    now: Float,
    from: Float,
    to: Float,
): Float = ((now - from) / (to - from)).coerceIn(0f, 1f)

/** The whole reveal, in milliseconds: the rest of the constants are moments in it. */
private const val REVEAL_MILLIS = 2_600f
private const val OPEN_AT = 800f
private const val LID_DONE = 1_100f
private const val FADE_FROM = 1_100f
private const val FADE_TO = 1_500f
private const val POP_FROM = 850f
private const val POP_PEAK = 1_150f
private const val POP_TO = 1_350f
private const val TEXT_FROM = 1_200f
private const val TEXT_TO = 1_550f
private const val STAGE_FROM = 1_500f
private const val STAGE_TO = 1_850f
private const val BACKDROP_FROM = 1_700f
private const val BACKDROP_TO = 2_400f
private const val HINT_FROM = 2_300f

private const val SHAKE_PERIOD = 120f
private const val SHAKE_DEGREES = 7f
private const val LID_LIFT = 4f
private const val SLAT_ALPHA = 0.35f
private const val CRATE_GRID = 16f
private const val CRATE_SIZE = 128
private const val BADGE_SIZE = 72
private const val BADGE_RISE = 0.15f
private const val ICON_SIZE = 40
private const val POP_OVERSHOOT = 1.15f
private const val STAGE_HEIGHT = 120
