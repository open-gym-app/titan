package com.titan.core.ui.component.titan

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.PetForm

/**
 * How a piece of gear looks on its own, in the inventory's slot buttons, bag cells, silhouettes and sheets:
 * [piecePixels] cut from the sprite as [form] wears it, except for the pieces that drawing does not show whole.
 */
internal fun pieceIconPixels(
    gear: Gear,
    form: PetForm? = null,
): List<SpritePixel> = PIECE_ICONS[gear] ?: piecePixels(gear, form)

private val PIECE_ICONS: Map<Gear, List<SpritePixel>> by lazy {
    mapOf(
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
        Gear.YOGA_MAT to icon(
            " ############## ",
            "#aaa:aaa:aa#aaa#",
            "#haa:aaa:a#a##a#",
            "#aaa:aaa:a#a#:a#",
            "#aaa:aaa:a#a##a#",
            "#aaa:aaa:aa#aaa#",
            " ############## ",
        ),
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
        Gear.WRAPS to icon(
            "  ####        ",
            " #....#       ",
            "#..##..#      ",
            "#.#aa#.#######",
            "#..##..#.a.a.#",
            " #....####### ",
            "  ####        ",
        ),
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
