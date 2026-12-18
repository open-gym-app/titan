package com.titan.core.ui.component.titan

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.TitanSpriteColors
import com.titan.core.ui.theme.TitanTheme
import kotlin.math.floor

/**
 * The titan: one pixel sprite, "a dumbbell with a face", in the app's ink, paper and accent.
 *
 * Every pose is the same drawing ([TITAN_SPRITE]) moved in whole pixels on stepped timing
 * ([TitanPoses]); props — the barbell, the food, the water, the ghost — switch on per pose.
 *
 * ### Whole pixels only
 *
 * The sprite is 64 x 40 sprite pixels and is drawn at the largest **whole** number of device
 * pixels per sprite pixel that fits ([pixelScale]), centred on the bottom of the space it is
 * given, with no filtering. A fractional scale would smear every edge the drawing is made of.
 *
 * ### Motion
 *
 * The loop runs off the frame clock and is read **only in the draw phase**, so a pose that moves
 * redraws the canvas without recomposing anything around it. A pose change crossfades over
 * 220 ms. With reduced motion ([LocalReducedMotion]) or [still], nothing moves: each pose is its
 * readable mid-pose frame, and the change is a cut.
 *
 * @param activity what the titan is doing; the pose follows.
 * @param look the titan to draw ([TitanLook]): its species form, the same tree and poses in the
 *   form's own pixels and palette ([TitanFormArt]), or the dumbbell for no form (the mascot, the
 *   egg's reveal, every unknown species); the gear worn, each piece on its part of the body in
 *   every pose, fitted to the form's body (a key this build cannot draw draws nothing); and the
 *   steadfast trim on the form's branch mark. It is set on the sprite's node as [TitanLookKey].
 * @param ghost draws the sprite in the faint ink: the past self a spar is fought against.
 * @param bare leaves out the ground and the water, for a host that draws its own across a wider
 *   stage — the dock does.
 * @param still holds the pose's still frame whatever the motion setting.
 * @param fit draws a portrait rather than a stage: cropped to the pixels the titan and its gear
 *   cover in the pose, scaled up to fill the space at the largest whole scale that fits, centred
 *   both ways, with no ground and no water. For a cell — a roster row — where the 64 x 40 stage
 *   would leave a small figure standing at the bottom.
 * @param contentDescription what the portrait says to a screen reader; the sprite is one node.
 */
@Composable
fun TitanSprite(
    activity: TitanActivity,
    look: TitanLook,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    ghost: Boolean = false,
    bare: Boolean = false,
    still: Boolean = false,
    fit: Boolean = false,
) {
    val art = look.form?.let { TITAN_FORM_ART[it.key] }
    val reducedMotion = LocalReducedMotion.current || still
    val colors = TitanTheme.sprite
    val semantics = if (contentDescription != null) {
        Modifier.clearAndSetSemantics {
            this.contentDescription = contentDescription
            role = Role.Image
            this[TitanLookKey] = look
        }
    } else {
        Modifier.clearAndSetSemantics { this[TitanLookKey] = look }
    }

    // Crossfade lays its content out from the top start, so a space that is not 64:40 would
    // leave the canvas in its corner; the box is what puts it centred on the bottom.
    Box(
        modifier = modifier.then(semantics),
        contentAlignment = if (fit) Alignment.Center else Alignment.BottomCenter,
    ) {
        Crossfade(
            targetState = activity,
            animationSpec = if (reducedMotion) snap() else tween(POSE_CHANGE_MILLIS),
            label = "titan pose",
        ) { pose ->
            val clock = remember { mutableLongStateOf(0L) }
            if (!reducedMotion) {
                LaunchedEffect(pose) {
                    val start = withInfiniteAnimationFrameMillis { it }
                    // An infinite animation's frames: a test's clock does not wait for them to settle.
                    while (true) withInfiniteAnimationFrameMillis { clock.longValue = it - start }
                }
            }
            val canvas = if (fit) {
                Modifier.fillMaxSize()
            } else {
                Modifier.aspectRatio(SPRITE_WIDTH / SPRITE_HEIGHT.toFloat())
            }
            Canvas(modifier = canvas) {
                val frame = TitanPoses.frame(pose, clock.longValue, still = reducedMotion)
                val drawn = Look(art, look.steadfast, look.gear, ghost)
                drawSprite(frame, colors, drawn, bare = bare || fit, fit = fit)
            }
        }
    }
}

/** The largest whole number of device pixels per sprite pixel that fits [width] by [height]. */
internal fun pixelScale(
    width: Float,
    height: Float,
): Int = minOf(width / SPRITE_WIDTH, height / SPRITE_HEIGHT).toInt().coerceAtLeast(1)

/**
 * The layer [this] piece is drawn as: the headband, the shades and the crown in the generated
 * sprite, the rest in [TITAN_GEAR_BEHIND] and [TITAN_GEAR_FRONT]. Exhaustive, so a new piece cannot
 * be added to the catalogue without a picture.
 */
@Suppress("CyclomaticComplexMethod") // One branch per piece of gear.
internal fun Gear.spritePart(): SpritePart =
    when (this) {
        Gear.HEADBAND -> SpritePart.HEADBAND
        Gear.CROWN -> SpritePart.CROWN
        Gear.CAP -> SpritePart.CAP
        Gear.BEANIE -> SpritePart.BEANIE
        Gear.HELMET -> SpritePart.HELMET
        Gear.LAUREL -> SpritePart.LAUREL
        Gear.SHADES -> SpritePart.SHADES
        Gear.GOGGLES -> SpritePart.GOGGLES
        Gear.GLASSES -> SpritePart.GLASSES
        Gear.EYE_PATCH -> SpritePart.EYE_PATCH
        Gear.MONOCLE -> SpritePart.MONOCLE
        Gear.STAR_SHADES -> SpritePart.STAR_SHADES
        Gear.SCARF -> SpritePart.SCARF
        Gear.BANDANA -> SpritePart.BANDANA
        Gear.WHISTLE -> SpritePart.WHISTLE
        Gear.TOWEL -> SpritePart.TOWEL
        Gear.CHAIN -> SpritePart.CHAIN
        Gear.MEDAL -> SpritePart.MEDAL
        Gear.BACKPACK -> SpritePart.BACKPACK
        Gear.YOGA_MAT -> SpritePart.YOGA_MAT
        Gear.CAPE -> SpritePart.CAPE
        Gear.WINGS -> SpritePart.WINGS
        Gear.JETPACK -> SpritePart.JETPACK
        Gear.CHALK -> SpritePart.CHALK
        Gear.GLOVES -> SpritePart.GLOVES
        Gear.WRAPS -> SpritePart.WRAPS
        Gear.SHAKER -> SpritePart.SHAKER
        Gear.KETTLEBELL -> SpritePart.KETTLEBELL
        Gear.BOXING_GLOVES -> SpritePart.BOXING_GLOVES
    }

/** The layer each piece of gear is drawn as, by its key. */
private val GEAR_LAYERS: Map<String, SpritePart> = Gear.entries.associate { it.key to it.spritePart() }

/**
 * The slot each gear layer is worn in, for fitting a layer to a body by where it is worn rather
 * than by naming every piece.
 */
internal val GEAR_SLOT_OF_PART: Map<SpritePart, GearSlot> = Gear.entries.associate { it.spritePart() to it.slot }

private val GEAR_PARTS: Set<SpritePart> = GEAR_LAYERS.values.toSet()

/** What is drawn, as against how it moves: the form, its trim, the gear and the ghost. */
private class Look(
    val art: TitanFormArt?,
    val steadfast: Boolean,
    val gear: Collection<String>,
    val ghost: Boolean,
)

private fun DrawScope.drawSprite(
    pose: PoseFrame,
    colors: TitanSpriteColors,
    look: Look,
    bare: Boolean,
    fit: Boolean,
) {
    val art = look.art
    // In the pool a form rises by its own lift, so its eyes stay above the water.
    val frame = if (art != null && pose.showWater) pose.lifted(art.swimLift) else pose
    val worn = look.gear.mapNotNullTo(mutableSetOf(), GEAR_LAYERS::get)
    val hidden = frame.hidden + (GEAR_PARTS - worn)
    val sprite = art?.sprite ?: TITAN_SPRITE
    val front = art?.gearFront ?: TITAN_GEAR_FRONT
    val behind = art?.gearBehind ?: TITAN_GEAR_BEHIND
    val crop = if (fit) {
        listOf(behind, sprite, front)
            .mapNotNull { visibleBounds(it, frame, hidden) }
            .reduceOrNull(SpriteBounds::union)
    } else {
        null
    }
    val (unit, origin) = placement(size, crop, SPRITE_WIDTH, SPRITE_HEIGHT)
    val ink = { color: SpriteInk ->
        when {
            look.ghost -> ghostInk(color, colors)
            art != null && color in FORM_INKS -> art.colorOf(color, look.steadfast)
            else -> colors.of(color)
        }
    }

    val draw = {
        if (!bare) {
            drawRect(
                colors.ground,
                origin + Offset(0f, groundTop(unit)),
                Size(SPRITE_WIDTH * unit, hairline(unit)),
            )
            if (frame.showDash) drawDashes(origin, unit, frame.dashShift, colors.faint)
        }
        // What is worn on the back stays out of what is worn in front, holes and all.
        val held = frontFootprint(listOf(sprite, front), frame, hidden)
        drawNode(behind, frame, hidden, origin, unit, 0 to 0, 1f, ink, held)
        drawNode(sprite, frame, hidden, origin, unit, 0 to 0, 1f, ink)
        drawNode(front, frame, hidden, origin, unit, 0 to 0, 1f, ink)
        if (frame.showWater && !bare) drawWater(origin, unit, frame.waveShift, colors)
    }
    if (frame.clip) {
        clipRect(origin.x, origin.y, origin.x + SPRITE_WIDTH * unit, origin.y + SPRITE_HEIGHT * unit) { draw() }
    } else {
        draw()
    }
}

/** The grid cells this pixel covers, moved by [at]. */
private fun SpritePixel.cells(at: Pair<Int, Int>): List<GridCell> =
    (x until x + width).flatMap { column -> (y until y + height).map { row -> column + at.first to row + at.second } }

@Suppress("LongParameterList")
private fun DrawScope.drawNode(
    node: SpriteNode,
    frame: PoseFrame,
    hidden: Set<SpritePart>,
    origin: Offset,
    unit: Float,
    shift: Pair<Int, Int>,
    alpha: Float,
    ink: (SpriteInk) -> Color,
    mask: Set<GridCell> = emptySet(),
) {
    if (node.part in hidden) return
    val own = frame.offsets[node.part] ?: (0 to 0)
    val at = (shift.first + own.first) to (shift.second + own.second)
    val opacity = alpha * node.alpha * (frame.alphas[node.part] ?: 1f)
    if (opacity <= 0f) return

    // Eyes shut from the top down, towards their bottom edge; the mouth chomps from the bottom up.
    val eyeBottom = if (node.part == SpritePart.EYE) node.pixels.maxOfOrNull { it.y + it.height } ?: 0 else 0
    node.pixels.forEach { pixel ->
        var y = pixel.y.toFloat()
        var h = pixel.height.toFloat()
        when (node.part) {
            SpritePart.EYE -> {
                y = eyeBottom - (eyeBottom - y) * frame.eyeScale
                h *= frame.eyeScale
            }

            SpritePart.MOUTH -> h *= frame.mouthScale

            else -> Unit
        }
        val cells = if (mask.isEmpty()) emptyList() else pixel.cells(at)
        if (cells.none { it in mask }) {
            drawRect(
                color = ink(pixel.ink),
                topLeft = origin + Offset((pixel.x + at.first) * unit, (y + at.second) * unit),
                size = Size(pixel.width * unit, h * unit),
                alpha = opacity,
            )
        } else {
            // Cut cell by cell around [mask].
            cells.filterNot { it in mask }.forEach { (x, cellY) ->
                drawRect(
                    color = ink(pixel.ink),
                    topLeft = origin + Offset(x * unit, cellY * unit),
                    size = Size(unit, unit),
                    alpha = opacity,
                )
            }
        }
    }
    node.children.forEach { drawNode(it, frame, hidden, origin, unit, at, opacity, ink, mask) }
}

private fun DrawScope.drawDashes(
    origin: Offset,
    unit: Float,
    shift: Float,
    color: Color,
) {
    // A whole period left of the grid, so the dash sliding in from the left edge is always
    // there; and each dash is cut to the grid, because a walk is not clipped.
    var x = shift % (DASH * 2) - DASH * 2
    while (x < SPRITE_WIDTH) {
        val left = maxOf(x, 0f)
        val right = minOf(x + DASH, SPRITE_WIDTH.toFloat())
        if (right > left) {
            drawRect(color, origin + Offset(left * unit, groundTop(unit)), Size((right - left) * unit, hairline(unit)))
        }
        x += DASH * 2
    }
}

/**
 * Where the ground line starts, snapped down to a whole device pixel: [GROUND_Y] is not a whole
 * sprite pixel, and an edge between device pixels is drawn smeared across both.
 */
private fun groundTop(unit: Float): Float = floor(GROUND_Y * unit)

/** Half a sprite pixel, the ground's and the surface's thickness, in whole device pixels. */
private fun hairline(unit: Float): Float = maxOf(1f, floor(unit / 2))

/** The pool: a stepped surface, one pixel high, running from off the left edge. */
private fun DrawScope.drawWater(
    origin: Offset,
    unit: Float,
    shift: Int,
    colors: TitanSpriteColors,
) {
    var x = -WAVE_START + shift
    var up = false
    while (x < SPRITE_WIDTH) {
        val top = if (up) WATER_TOP - 1 else WATER_TOP
        drawRect(
            colors.water,
            origin + Offset(x * unit, top * unit),
            Size(WAVE_STEP * unit, (SPRITE_HEIGHT - top) * unit),
            WATER_ALPHA,
        )
        drawRect(colors.waterLine, origin + Offset(x * unit, top * unit), Size(WAVE_STEP * unit, hairline(unit)))
        x += WAVE_STEP
        up = !up
    }
}

internal fun TitanSpriteColors.of(ink: SpriteInk): Color =
    when (ink) {
        SpriteInk.K -> this.ink

        SpriteInk.W -> head

        SpriteInk.S -> headShade

        SpriteInk.G -> plate

        SpriteInk.H -> plateLight

        SpriteInk.E -> feet

        SpriteInk.D -> feetShadow

        SpriteInk.L -> feetLight

        SpriteInk.ACCENT -> spark

        SpriteInk.BAR -> bar

        SpriteInk.FAINT -> faint

        SpriteInk.GHOST -> ghost

        SpriteInk.FOOD -> food

        SpriteInk.WATER -> water

        SpriteInk.WATER_LINE -> waterLine

        // A form's own inks come from its palette; without one they fall back to the
        // dumbbell's nearest, so a stray pixel is still drawn in the app's colours.
        SpriteInk.BODY, SpriteInk.BODY_LIGHT -> head

        SpriteInk.BODY_SHADE -> headShade

        SpriteInk.DETAIL -> plate

        SpriteInk.DETAIL_LIGHT -> plateLight

        SpriteInk.IRIS -> this.ink

        SpriteInk.MARK -> spark
    }

/**
 * The past self: outlines in the faint ink, everything else in the ghost's paper — but a form's
 * shade, dark detail and mark in the faint ink too, so its features still read.
 */
private fun ghostInk(
    ink: SpriteInk,
    colors: TitanSpriteColors,
): Color = if (ink in GHOST_FAINT) colors.faint else colors.ghost

private val GHOST_FAINT = setOf(SpriteInk.K, SpriteInk.BODY_SHADE, SpriteInk.DETAIL, SpriteInk.MARK)

/** [this] frame with the whole titan raised by [lift] sprite pixels. */
private fun PoseFrame.lifted(lift: Int): PoseFrame {
    val (x, y) = offsets[SpritePart.ME] ?: (0 to 0)
    return copy(offsets = offsets + (SpritePart.ME to (x to y - lift)))
}

private const val SPRITE_WIDTH = 64
private const val SPRITE_HEIGHT = 40
private const val GROUND_Y = 35.2f
private const val DASH = 2f
private const val WAVE_START = 8
private const val WAVE_STEP = 2
private const val WATER_TOP = 27
private const val WATER_ALPHA = 0.85f
private const val POSE_CHANGE_MILLIS = 220

// ─── Previews ───────────────────────────────────────────────────────────────────────────

@Preview(name = "Titan sprite, every pose", widthDp = 360, heightDp = 640)
@Composable
fun TitanSpritePosesPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) { SpriteCatalogue() }
}

@Preview(name = "Titan sprite, every pose, dark", widthDp = 360, heightDp = 640)
@Composable
fun TitanSpritePosesDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) { SpriteCatalogue() }
}

@Preview(name = "Titan sprite, every piece of gear, slot by slot", widthDp = 480, heightDp = 460)
@Composable
fun TitanSpriteGearPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) { GearCatalogue() }
}

@Preview(name = "Titan sprite, every piece of gear, dark", widthDp = 480, heightDp = 460)
@Composable
fun TitanSpriteGearDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) { GearCatalogue() }
}

/** One row per slot, each piece worn alone. */
@Composable
private fun GearCatalogue() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            GearSlot.entries.forEach { slot ->
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
                    val pieces = Gear.entries.filter { it.slot == slot }
                    pieces.forEach { piece ->
                        TitanSprite(
                            activity = TitanActivity.IDLE,
                            look = TitanLook(form = null, gear = listOf(piece.key), steadfast = false),
                            contentDescription = piece.key,
                            modifier = Modifier.weight(1f).height(GEAR_PREVIEW_HEIGHT.dp),
                        )
                    }
                    repeat(GEAR_PREVIEW_COLUMNS - pieces.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SpriteCatalogue() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        ) {
            TitanActivity.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
                    pair.forEach { activity ->
                        TitanSprite(
                            activity = activity,
                            look = TitanLook(form = null, gear = PREVIEW_GEAR.getValue(activity), steadfast = false),
                            contentDescription = activity.key,
                            modifier = Modifier.weight(1f).height(PREVIEW_HEIGHT.dp),
                        )
                    }
                }
            }
            TitanSprite(
                activity = TitanActivity.IDLE,
                look = TitanLook(form = null, gear = listOf("crown"), steadfast = false),
                ghost = true,
                contentDescription = "ghost",
                modifier = Modifier.fillMaxWidth().height(PREVIEW_HEIGHT.dp),
            )
        }
    }
}

private const val PREVIEW_HEIGHT = 120
private const val GEAR_PREVIEW_HEIGHT = 80
private const val GEAR_PREVIEW_COLUMNS = 6

/** Every piece of gear, worn across the poses so each is seen moving with the body: a form's too. */
internal val PREVIEW_GEAR: Map<TitanActivity, List<String>> = mapOf(
    TitanActivity.IDLE to listOf("cap", "scarf"),
    TitanActivity.WALK to listOf("cape", "medal"),
    TitanActivity.RUN to listOf("shades", "headband"),
    TitanActivity.SWIM to listOf("crown"),
    TitanActivity.TRAIN to listOf("headband", "chalk", "cape"),
    TitanActivity.REST to listOf("cap", "medal"),
    TitanActivity.EAT to listOf("shades", "scarf", "chalk"),
)
