package com.titan.core.ui.component.titan

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color

/**
 * One species form's art: what [TITAN_FORMS] generates for each `species.stage[.branch]` key.
 *
 * A form is not a new drawing. It is the dumbbell's own tree ([TITAN_SPRITE]) with the pixels of
 * [SpritePart.HEAD] (and its brow, eyes and smile) and of both legs swapped for the form's, and
 * every other part moved by the form's anchors so the bar, the food and the water still meet it:
 * see [sprite]. The gear is fitted to the form's body ([FormGear]).
 *
 * @property key the form key, a storage contract: `species.stage[.branch]`.
 * @property name the form's name.
 * @property palette the form's own inks, fixed in both themes, in [FORM_INKS] order.
 * @property gearDy how far the bar, the core and the zz move down: the form's head top less the
 *   dumbbell's.
 * @property faceDy how far the mouth and the food's path move down: the form's eye row less the
 *   dumbbell's.
 * @property swimLift how far the form rises in the pool, so its eyes stay above the water.
 * @property shadowWidth the shadow's width, centred under the form.
 */
@Suppress("LongParameterList") // One argument a part, as the generator writes them.
internal class TitanFormArt(
    val key: String,
    @param:StringRes @get:StringRes val name: Int,
    val palette: List<Color>,
    val gearDy: Int,
    val faceDy: Int,
    val swimLift: Int,
    val shadowWidth: Int,
    head: String,
    brow: String,
    eye: String,
    smile: String,
    legLeft: String,
    legRight: String,
) {
    private val runs = mapOf(
        SpritePart.HEAD to head,
        SpritePart.BROW to brow,
        SpritePart.EYE to eye,
        SpritePart.SMILE to smile,
        SpritePart.LEG_L to legLeft,
        SpritePart.LEG_R to legRight,
    )

    /** The form's own pixels of [part]: empty for a part the form does not draw. */
    fun pixels(part: SpritePart): List<SpritePixel> = decode(runs[part].orEmpty())

    /** The gear, fitted to this form's body. */
    private val gear by lazy { FormGear(this) }

    /** The whole sprite in this form, built once, the first time it is drawn. */
    val sprite: SpriteNode by lazy { TITAN_SPRITE.reshaped(this, gear, dy = 0) }

    /** [TITAN_GEAR_BEHIND] on this form. */
    val gearBehind: SpriteNode get() = gear.behind

    /** [TITAN_GEAR_FRONT] on this form. */
    val gearFront: SpriteNode get() = gear.front

    /** Where hats sit on this form ([FormGear.hatBand]). */
    val hatBand: HatBand get() = gear.hatBand

    /** The colour of one of the form's own inks; [steadfast] gilds the branch mark. */
    fun colorOf(
        ink: SpriteInk,
        steadfast: Boolean,
    ): Color = if (ink == SpriteInk.MARK && steadfast) STEADFAST_GOLD else palette[FORM_INKS.indexOf(ink)]
}

/** The forms by key; a key this build has no art for draws the dumbbell instead. */
internal val TITAN_FORM_ART: Map<String, TitanFormArt> by lazy { TITAN_FORMS.associateBy { it.key } }

/** A form's own inks, in the order of its palette and of the generator's "BSLDWEM". */
internal val FORM_INKS = listOf(
    SpriteInk.BODY,
    SpriteInk.BODY_SHADE,
    SpriteInk.BODY_LIGHT,
    SpriteInk.DETAIL,
    SpriteInk.DETAIL_LIGHT,
    SpriteInk.IRIS,
    SpriteInk.MARK,
)

/** The steadfast titan's trim: its branch mark in gold. */
internal val STEADFAST_GOLD = Color(0xFFF2C14E)

/** The parts a form draws itself, under its head. */
private val FACE = listOf(SpritePart.BROW, SpritePart.EYE, SpritePart.SMILE)

/** What moves with the head's top, and what with the eyes; the gear is fitted instead. */
private val ON_THE_HEAD = setOf(SpritePart.CORE, SpritePart.BAR, SpritePart.Z)
private val ON_THE_FACE = setOf(SpritePart.MOUTH, SpritePart.FOOD_ACC)

/** The dumbbell's shadow row, and the column the sprite is centred on. */
private const val SHADOW_Y = 35
private const val CENTRE_X = 32

/** The ink letters a run string uses, after `K`: one a form ink, in [FORM_INKS] order. */
private const val FORM_INK_LETTERS = "BSLDWEM"
private const val RUN_LENGTH = 4

/** [this] node with the form's pixels and anchors, its subtree moved down by [dy] already. */
private fun SpriteNode.reshaped(
    art: TitanFormArt,
    gear: FormGear,
    dy: Int,
): SpriteNode {
    val shift = dy +
        when (part) {
            in ON_THE_HEAD -> art.gearDy
            in ON_THE_FACE -> art.faceDy
            else -> 0
        }
    val own = when (part) {
        SpritePart.HEAD, SpritePart.LEG_L, SpritePart.LEG_R -> art.pixels(part)

        SpritePart.SHADOW -> listOf(px(CENTRE_X - art.shadowWidth / 2, SHADOW_Y, art.shadowWidth, 1, SpriteInk.K))

        // The bite is the head's paper over the food; on a form, the head is its body.
        SpritePart.BITE -> pixels.map { px(it.x, it.y + shift, it.width, it.height, SpriteInk.BODY) }

        else -> (gear.fit(part, pixels) ?: pixels).map { px(it.x, it.y + shift, it.width, it.height, it.ink) }
    }
    val kept = children.filter { part != SpritePart.HEAD || it.part !in FACE }.map { it.reshaped(art, gear, shift) }
    val face = if (part == SpritePart.HEAD) FACE.map { node(it, pixels = art.pixels(it)) } else emptyList()
    return SpriteNode(part, alpha, own, face + kept)
}

/** A run string's pixels: see [TITAN_FORMS]. */
private fun decode(runs: String): List<SpritePixel> =
    runs.chunked(RUN_LENGTH).map { run ->
        px(
            x = FORM_DIGITS.indexOf(run[0]),
            y = FORM_DIGITS.indexOf(run[1]),
            width = FORM_DIGITS.indexOf(run[2]),
            height = 1,
            ink = if (run.last() == 'K') SpriteInk.K else FORM_INKS[FORM_INK_LETTERS.indexOf(run.last())],
        )
    }
