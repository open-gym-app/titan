package com.titan.core.ui.component.titan

import com.titan.core.ui.component.titan.SpriteInk.ACCENT
import com.titan.core.ui.component.titan.SpriteInk.BAR
import com.titan.core.ui.component.titan.SpriteInk.D
import com.titan.core.ui.component.titan.SpriteInk.E
import com.titan.core.ui.component.titan.SpriteInk.FAINT
import com.titan.core.ui.component.titan.SpriteInk.FOOD
import com.titan.core.ui.component.titan.SpriteInk.G
import com.titan.core.ui.component.titan.SpriteInk.H
import com.titan.core.ui.component.titan.SpriteInk.K
import com.titan.core.ui.component.titan.SpriteInk.L
import com.titan.core.ui.component.titan.SpriteInk.S
import com.titan.core.ui.component.titan.SpriteInk.W
import com.titan.core.ui.component.titan.SpriteInk.WATER_LINE

/*
 * The titan, pixel by pixel: GENERATED from the Titan Companion canvas's sprite artboard
 * (`Titan.dc.html`). One unit is one sprite pixel on a 64 x 40 grid; a rect is
 * `px(x, y, width, height, ink)`. The tree is the drawing's own grouping, because the poses move
 * whole groups — see [TitanPoses].
 *
 * Do not edit by hand: regenerate from the artboard instead, so the two cannot drift.
 */

/** The sprite, 342 rects. */
internal val TITAN_SPRITE: SpriteNode =
    node(
        SpritePart.ROOT,
        children = listOf(
            node(
                SpritePart.SHADOW,
                alpha = 0.12f,
                pixels = listOf(
                    px(20, 35, 24, 1, K),
                ),
            ),
            node(
                SpritePart.SPEED,
                pixels = listOf(
                    px(6, 20, 7, 1, FAINT),
                    px(3, 25, 8, 1, FAINT),
                    px(7, 30, 6, 1, FAINT),
                ),
            ),
            node(
                SpritePart.ME,
                children = listOf(
                    node(
                        SpritePart.LEAN,
                        children = listOf(
                            node(
                                SpritePart.LEG_L,
                                pixels = listOf(
                                    px(27, 30, 1, 1, K),
                                    px(28, 30, 3, 1, E),
                                    px(31, 30, 1, 1, K),
                                    px(26, 31, 1, 1, K),
                                    px(27, 31, 1, 1, L),
                                    px(28, 31, 3, 1, E),
                                    px(31, 31, 1, 1, K),
                                    px(26, 32, 1, 1, K),
                                    px(27, 32, 4, 1, E),
                                    px(31, 32, 1, 1, K),
                                    px(26, 33, 1, 1, K),
                                    px(27, 33, 4, 1, D),
                                    px(31, 33, 1, 1, K),
                                    px(27, 34, 4, 1, K),
                                ),
                            ),
                            node(
                                SpritePart.LEG_R,
                                pixels = listOf(
                                    px(32, 30, 1, 1, K),
                                    px(33, 30, 3, 1, E),
                                    px(36, 30, 1, 1, K),
                                    px(32, 31, 1, 1, K),
                                    px(33, 31, 3, 1, E),
                                    px(36, 31, 1, 1, L),
                                    px(37, 31, 1, 1, K),
                                    px(32, 32, 1, 1, K),
                                    px(33, 32, 4, 1, E),
                                    px(37, 32, 1, 1, K),
                                    px(32, 33, 1, 1, K),
                                    px(33, 33, 4, 1, D),
                                    px(37, 33, 1, 1, K),
                                    px(33, 34, 4, 1, K),
                                ),
                            ),
                            node(
                                SpritePart.UPPER,
                                children = listOf(
                                    node(
                                        SpritePart.FX,
                                        children = listOf(
                                            node(
                                                SpritePart.CORE,
                                                pixels = listOf(
                                                    px(31, 10, 2, 3, ACCENT),
                                                    px(27, 10, 1, 1, ACCENT),
                                                    px(28, 11, 1, 1, ACCENT),
                                                    px(29, 12, 1, 1, ACCENT),
                                                    px(36, 10, 1, 1, ACCENT),
                                                    px(35, 11, 1, 1, ACCENT),
                                                    px(34, 12, 1, 1, ACCENT),
                                                ),
                                            ),
                                        ),
                                    ),
                                    node(
                                        SpritePart.BAR,
                                        pixels = listOf(
                                            px(9, 14, 46, 1, BAR),
                                            px(9, 11, 2, 7, ACCENT),
                                            px(53, 11, 2, 7, ACCENT),
                                            px(11, 12, 1, 5, BAR),
                                            px(52, 12, 1, 5, BAR),
                                        ),
                                    ),
                                    node(
                                        SpritePart.HEAD,
                                        pixels = listOf(
                                            px(20, 15, 5, 1, K),
                                            px(39, 15, 5, 1, K),
                                            px(19, 16, 1, 1, K),
                                            px(20, 16, 5, 1, W),
                                            px(25, 16, 1, 1, K),
                                            px(38, 16, 1, 1, K),
                                            px(39, 16, 5, 1, W),
                                            px(44, 16, 1, 1, K),
                                            px(19, 17, 1, 1, K),
                                            px(20, 17, 5, 1, W),
                                            px(25, 17, 1, 1, K),
                                            px(38, 17, 1, 1, K),
                                            px(39, 17, 5, 1, W),
                                            px(44, 17, 1, 1, K),
                                            px(17, 18, 3, 1, K),
                                            px(20, 18, 5, 1, W),
                                            px(25, 18, 14, 1, K),
                                            px(39, 18, 5, 1, W),
                                            px(44, 18, 3, 1, K),
                                            px(16, 19, 1, 1, K),
                                            px(17, 19, 2, 1, G),
                                            px(19, 19, 1, 1, K),
                                            px(20, 19, 24, 1, W),
                                            px(44, 19, 1, 1, K),
                                            px(45, 19, 2, 1, G),
                                            px(47, 19, 1, 1, K),
                                            px(16, 20, 1, 1, K),
                                            px(17, 20, 1, 1, H),
                                            px(18, 20, 1, 1, G),
                                            px(19, 20, 1, 1, K),
                                            px(20, 20, 24, 1, W),
                                            px(44, 20, 1, 1, K),
                                            px(45, 20, 1, 1, G),
                                            px(46, 20, 1, 1, H),
                                            px(47, 20, 1, 1, K),
                                            px(16, 21, 1, 1, K),
                                            px(17, 21, 1, 1, H),
                                            px(18, 21, 1, 1, G),
                                            px(19, 21, 1, 1, K),
                                            px(20, 21, 24, 1, W),
                                            px(44, 21, 1, 1, K),
                                            px(45, 21, 1, 1, G),
                                            px(46, 21, 1, 1, H),
                                            px(47, 21, 1, 1, K),
                                            px(16, 22, 1, 1, K),
                                            px(17, 22, 2, 1, G),
                                            px(19, 22, 1, 1, K),
                                            px(20, 22, 24, 1, W),
                                            px(44, 22, 1, 1, K),
                                            px(45, 22, 2, 1, G),
                                            px(47, 22, 1, 1, K),
                                            px(16, 23, 1, 1, K),
                                            px(17, 23, 2, 1, G),
                                            px(19, 23, 1, 1, K),
                                            px(20, 23, 24, 1, W),
                                            px(44, 23, 1, 1, K),
                                            px(45, 23, 2, 1, G),
                                            px(47, 23, 1, 1, K),
                                            px(16, 24, 1, 1, K),
                                            px(17, 24, 2, 1, G),
                                            px(19, 24, 1, 1, K),
                                            px(20, 24, 24, 1, W),
                                            px(44, 24, 1, 1, K),
                                            px(45, 24, 2, 1, G),
                                            px(47, 24, 1, 1, K),
                                            px(16, 25, 1, 1, K),
                                            px(17, 25, 2, 1, G),
                                            px(19, 25, 1, 1, K),
                                            px(20, 25, 24, 1, W),
                                            px(44, 25, 1, 1, K),
                                            px(45, 25, 2, 1, G),
                                            px(47, 25, 1, 1, K),
                                            px(16, 26, 1, 1, K),
                                            px(17, 26, 2, 1, G),
                                            px(19, 26, 1, 1, K),
                                            px(20, 26, 24, 1, W),
                                            px(44, 26, 1, 1, K),
                                            px(45, 26, 2, 1, G),
                                            px(47, 26, 1, 1, K),
                                            px(16, 27, 1, 1, K),
                                            px(17, 27, 2, 1, G),
                                            px(19, 27, 1, 1, K),
                                            px(20, 27, 24, 1, W),
                                            px(44, 27, 1, 1, K),
                                            px(45, 27, 2, 1, G),
                                            px(47, 27, 1, 1, K),
                                            px(17, 28, 3, 1, K),
                                            px(20, 28, 5, 1, W),
                                            px(25, 28, 14, 1, S),
                                            px(39, 28, 5, 1, W),
                                            px(44, 28, 3, 1, K),
                                            px(19, 29, 1, 1, K),
                                            px(20, 29, 5, 1, W),
                                            px(25, 29, 14, 1, K),
                                            px(39, 29, 5, 1, W),
                                            px(44, 29, 1, 1, K),
                                            px(19, 30, 1, 1, K),
                                            px(20, 30, 5, 1, S),
                                            px(25, 30, 1, 1, K),
                                            px(38, 30, 1, 1, K),
                                            px(39, 30, 5, 1, S),
                                            px(44, 30, 1, 1, K),
                                            px(20, 31, 5, 1, K),
                                            px(39, 31, 5, 1, K),
                                        ),
                                        children = listOf(
                                            node(
                                                SpritePart.BROW,
                                                pixels = listOf(
                                                    px(25, 20, 2, 1, K),
                                                    px(26, 21, 4, 1, K),
                                                    px(37, 20, 2, 1, K),
                                                    px(34, 21, 4, 1, K),
                                                ),
                                            ),
                                            node(
                                                SpritePart.EYE,
                                                pixels = listOf(
                                                    px(27, 22, 2, 2, K),
                                                ),
                                            ),
                                            node(
                                                SpritePart.EYE,
                                                pixels = listOf(
                                                    px(35, 22, 2, 2, K),
                                                ),
                                            ),
                                            node(
                                                SpritePart.SMILE,
                                                pixels = listOf(
                                                    px(29, 25, 1, 1, K),
                                                    px(30, 26, 4, 1, K),
                                                    px(34, 25, 1, 1, K),
                                                ),
                                            ),
                                            node(
                                                SpritePart.MOUTH,
                                                pixels = listOf(
                                                    px(30, 25, 4, 2, K),
                                                ),
                                            ),
                                            node(
                                                SpritePart.HEADBAND,
                                                pixels = listOf(
                                                    px(20, 19, 24, 1, ACCENT),
                                                    px(40, 20, 1, 1, D),
                                                    px(41, 20, 1, 2, D),
                                                ),
                                            ),
                                            node(
                                                SpritePart.SHADES,
                                                pixels = listOf(
                                                    px(25, 22, 6, 2, K),
                                                    px(26, 24, 4, 1, K),
                                                    px(33, 22, 6, 2, K),
                                                    px(34, 24, 4, 1, K),
                                                    px(31, 22, 2, 1, K),
                                                    px(20, 22, 5, 1, K),
                                                    px(39, 22, 5, 1, K),
                                                    px(26, 22, 1, 1, H),
                                                    px(34, 22, 1, 1, H),
                                                ),
                                            ),
                                            node(
                                                SpritePart.CROWN,
                                                pixels = listOf(
                                                    px(27, 15, 1, 1, FOOD),
                                                    px(31, 15, 2, 1, FOOD),
                                                    px(36, 15, 1, 1, FOOD),
                                                    px(27, 16, 2, 1, FOOD),
                                                    px(31, 16, 2, 1, FOOD),
                                                    px(35, 16, 2, 1, FOOD),
                                                    px(27, 17, 10, 1, FOOD),
                                                    px(31, 17, 2, 1, ACCENT),
                                                ),
                                            ),
                                        ),
                                    ),
                                    node(
                                        SpritePart.Z,
                                        children = listOf(
                                            node(
                                                SpritePart.Z1,
                                                pixels = listOf(
                                                    px(46, 12, 3, 1, FAINT),
                                                    px(47, 13, 1, 1, FAINT),
                                                    px(46, 14, 3, 1, FAINT),
                                                ),
                                            ),
                                            node(
                                                SpritePart.Z2,
                                                pixels = listOf(
                                                    px(50, 6, 4, 1, FAINT),
                                                    px(52, 7, 1, 1, FAINT),
                                                    px(51, 8, 1, 1, FAINT),
                                                    px(50, 9, 4, 1, FAINT),
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                            node(
                                SpritePart.FOOD_ACC,
                                children = listOf(
                                    node(
                                        SpritePart.FOOD,
                                        pixels = listOf(
                                            px(35, 24, 2, 1, FOOD),
                                            px(34, 25, 4, 2, FOOD),
                                            px(35, 27, 2, 1, FOOD),
                                            px(36, 23, 1, 1, BAR),
                                        ),
                                        children = listOf(
                                            node(
                                                SpritePart.BITE,
                                                pixels = listOf(
                                                    px(34, 23, 2, 5, W),
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
            node(
                SpritePart.SPLASH,
                children = listOf(
                    node(
                        SpritePart.SPLASH_1,
                        pixels = listOf(
                            px(13, 24, 1, 1, WATER_LINE),
                            px(14, 25, 1, 1, WATER_LINE),
                            px(50, 24, 1, 1, WATER_LINE),
                            px(49, 25, 1, 1, WATER_LINE),
                        ),
                    ),
                    node(
                        SpritePart.SPLASH_2,
                        pixels = listOf(
                            px(12, 25, 1, 1, WATER_LINE),
                            px(14, 23, 1, 1, WATER_LINE),
                            px(51, 25, 1, 1, WATER_LINE),
                            px(49, 23, 1, 1, WATER_LINE),
                        ),
                    ),
                ),
            ),
        ),
    )
