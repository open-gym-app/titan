/*
 * Pixel art, drawn block by block on the sprite's grid: its coordinates are the drawing, the way
 * the generated sprite's are, and naming each would only rename the picture.
 */
@file:Suppress("MagicNumber")

package com.titan.core.ui.component.titan

import com.titan.core.ui.component.titan.SpriteInk.ACCENT
import com.titan.core.ui.component.titan.SpriteInk.FAINT
import com.titan.core.ui.component.titan.SpriteInk.FOOD
import com.titan.core.ui.component.titan.SpriteInk.H
import com.titan.core.ui.component.titan.SpriteInk.K
import com.titan.core.ui.component.titan.SpriteInk.W

/*
 * The gear the generated sprite ([TITAN_SPRITE]) does not draw, one layer per piece, drawn by hand
 * on the same 64 x 40 grid. The headband, the shades and the crown are the sprite's own.
 *
 * Each layer hangs under the same path of groups as the sprite's head (root, me, lean, upper,
 * head), with no pixels of their own, so every pose moves, hides and fades a piece exactly as it
 * moves the body it is worn on. The cape is drawn before the sprite, so the body covers it and
 * only its edges and hem show; everything else is drawn after, on top.
 */

/** Drawn under the sprite: what is worn on the back. */
internal val TITAN_GEAR_BEHIND: SpriteNode =
    onTheHead(
        node(
            SpritePart.CAPE,
            pixels = listOf(
                // The cloth behind the body, and the flare beside the plates.
                px(16, 19, 32, 14, ACCENT),
                px(15, 24, 1, 9, ACCENT),
                px(48, 24, 1, 9, ACCENT),
                px(14, 29, 1, 4, ACCENT),
                px(49, 29, 1, 4, ACCENT),
                // Its outline, stepping out as it falls, and the hem.
                px(15, 19, 1, 5, K),
                px(48, 19, 1, 5, K),
                px(14, 24, 1, 5, K),
                px(49, 24, 1, 5, K),
                px(13, 29, 1, 4, K),
                px(50, 29, 1, 4, K),
                px(13, 33, 38, 1, K),
            ),
        ),
    )

/** Drawn over the sprite: what is worn on the head, the neck and the hands. */
internal val TITAN_GEAR_FRONT: SpriteNode =
    onTheHead(
        // A cap between the ears, its peak to the right.
        node(
            SpritePart.CAP,
            pixels = listOf(
                px(28, 14, 8, 1, K),
                px(27, 15, 1, 1, K),
                px(28, 15, 8, 1, ACCENT),
                px(36, 15, 1, 1, K),
                px(26, 16, 1, 1, K),
                px(27, 16, 10, 1, ACCENT),
                px(29, 16, 2, 1, H),
                px(37, 16, 1, 1, K),
                px(26, 17, 17, 1, K),
            ),
        ),
        // A band round the neck, under the mouth, its tail hanging on the right.
        node(
            SpritePart.SCARF,
            pixels = listOf(
                px(20, 27, 24, 2, ACCENT),
                px(20, 29, 24, 1, K),
                px(39, 29, 3, 2, ACCENT),
                px(39, 31, 3, 1, K),
                px(38, 29, 1, 2, K),
                px(42, 29, 1, 2, K),
            ),
        ),
        // A gold medal on a ribbon, hanging under the mouth.
        node(
            SpritePart.MEDAL,
            pixels = listOf(
                px(30, 27, 1, 1, ACCENT),
                px(35, 27, 1, 1, ACCENT),
                px(31, 28, 4, 1, K),
                px(30, 29, 1, 2, K),
                px(31, 29, 4, 2, FOOD),
                px(32, 29, 1, 1, H),
                px(35, 29, 1, 2, K),
                px(31, 31, 4, 1, K),
            ),
        ),
        // Chalk on the plates the titan grips, and a little dust beside them.
        node(
            SpritePart.CHALK,
            pixels = listOf(
                px(17, 21, 2, 1, W),
                px(18, 23, 1, 2, W),
                px(17, 26, 1, 1, W),
                px(45, 20, 2, 1, W),
                px(45, 23, 1, 2, W),
                px(46, 26, 1, 1, W),
                px(14, 22, 1, 1, FAINT),
                px(15, 25, 1, 1, FAINT),
                px(49, 21, 1, 1, FAINT),
                px(48, 24, 1, 1, FAINT),
            ),
        ),
    )

/** [layers] under the same groups as the sprite's head, with no pixels of their own. */
private fun onTheHead(vararg layers: SpriteNode): SpriteNode =
    node(
        SpritePart.ROOT,
        children = listOf(
            node(
                SpritePart.ME,
                children = listOf(
                    node(
                        SpritePart.LEAN,
                        children = listOf(
                            node(
                                SpritePart.UPPER,
                                children = listOf(node(SpritePart.HEAD, children = layers.toList())),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )
