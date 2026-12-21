package com.titan.core.ui.component.titan

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.PetForm

/**
 * How a piece of gear looks on its own, in the inventory's slot buttons, bag cells, silhouettes and
 * sheets: [piecePixels] cut from the sprite as [form] wears it, except for the pieces that drawing
 * does not show whole.
 *
 * On the titan a back piece hides behind the body and a pair of gloves sits on two hands, so their
 * layers come in several parts (a yoga mat is two ends). Those pieces have a drawing of their own
 * here, one shape on its own small grid, in the sprite's inks.
 */
internal fun pieceIconPixels(
    gear: Gear,
    form: PetForm? = null,
): List<SpritePixel> = PIECE_ICONS[gear] ?: piecePixels(gear, form)

private val PIECE_ICONS: Map<Gear, List<SpritePixel>> by lazy {
    mapOf(
        // A laurel wreath, its two branches tied with a ribbon.
        Gear.LAUREL to icon(
            "  f        f  ",
            " ff        ff ",
            "ff f      f ff",
            " ff        ff ",
            "ff f      f ff",
            " fhf      fhf ",
            "  fff    fff  ",
            "    ffaaff    ",
            "     a  a     ",
        ),
        // A backpack from the front: its handle, flap and pocket.
        Gear.BACKPACK to icon(
            "   ####   ",
            "  #    #  ",
            " ######## ",
            "#aaaaaaaa#",
            "#ahaaaaaa#",
            "#aa####aa#",
            "#aa#..#aa#",
            "#aa#ah#aa#",
            "#aa####aa#",
            "#aaaaaaaa#",
            " ######## ",
        ),
        // A rolled yoga mat, its spiral end showing.
        Gear.YOGA_MAT to icon(
            " ############## ",
            "#aaa:aaa:aa#aaa#",
            "#haa:aaa:a#a##a#",
            "#aaa:aaa:a#a#:a#",
            "#aaa:aaa:a#a##a#",
            "#aaa:aaa:aa#aaa#",
            " ############## ",
        ),
        // A cape hanging from its gold clasp.
        Gear.CAPE to icon(
            "    ######    ",
            "   #aaffaa#   ",
            "  #aaaaaaaa#  ",
            "  #ahaaaaaa#  ",
            " #aaaaaaaaaa# ",
            " #ahaaaaaaaa# ",
            "#aaaaaaaaaaaa#",
            "#ahaaaaaaaaaa#",
            "#aaaaaaaaaaaa#",
            "##############",
        ),
        // A pair of wings spread from one harness.
        Gear.WINGS to icon(
            "###          ###",
            "#..##      ##..#",
            "#....##  ##....#",
            " #.s...##...s.# ",
            " #..s......s..# ",
            "  #..s....s..#  ",
            "  #.s.####.s.#  ",
            "   ###    ###   ",
        ),
        // A jetpack: two tanks on one strap, both firing.
        Gear.JETPACK to icon(
            " ####  #### ",
            "#bbbb##bbbb#",
            "#bhbb##bhbb#",
            "#bhbbbbbhbb#",
            "#bhbb##bhbb#",
            "#bhbb##bhbb#",
            "#bbbb##bbbb#",
            " ####  #### ",
            "  ##    ##  ",
            " affa  affa ",
            "  aa    aa  ",
        ),
        // A training glove and its cuff.
        Gear.GLOVES to icon(
            " # # # #   ",
            "#a#a#a#a#  ",
            "#aaaaaaa#  ",
            "#ahaaaaa###",
            "#aaaaaaaaa#",
            "#aaaaaaa## ",
            "#aaaaaaa#  ",
            " #######   ",
            " #.....#   ",
            " #######   ",
        ),
        // A hand wrap, rolled, its tail unwound.
        Gear.WRAPS to icon(
            "  ####        ",
            " #....#       ",
            "#..##..#      ",
            "#.#aa#.#######",
            "#..##..#.a.a.#",
            " #....####### ",
            "  ####        ",
        ),
        // A boxing glove and its cuff.
        Gear.BOXING_GLOVES to icon(
            "  ####  ",
            " #aaaa# ",
            "#aahaaa#",
            "#aaaaaa#",
            "#aaaa#a#",
            "#aaaaaa#",
            "########",
            "#......#",
            "########",
        ),
        // A block of chalk.
        Gear.CHALK to icon(
            " ######## ",
            "#........#",
            "#.:...:..#",
            "#....:...#",
            "#..:....:#",
            "#........#",
            " ######## ",
        ),
    )
}

/** Each character a pixel, as in the hand-drawn gear: a space is clear. */
private val INKS: Map<Char, SpriteInk> = mapOf(
    '#' to SpriteInk.K,
    '.' to SpriteInk.W,
    'a' to SpriteInk.ACCENT,
    'f' to SpriteInk.FOOD,
    'h' to SpriteInk.H,
    'b' to SpriteInk.BAR,
    's' to SpriteInk.S,
    ':' to SpriteInk.FAINT,
)

private fun icon(vararg rows: String): List<SpritePixel> =
    rows.flatMapIndexed { y, row ->
        row.mapIndexedNotNull { x, ink -> INKS[ink]?.let { px(x, y, 1, 1, it) } }
    }
