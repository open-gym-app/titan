package com.titan.core.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.titan.core.ui.theme.LocalReducedMotion
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * A one-shot scatter of pieces, drawn behind whatever it is celebrating.
 *
 * @param colors the palette pieces are cycled through — `TitanTheme.celebration.confetti`.
 * @param style how the pieces move.
 * @param pieceCount how many pieces.
 * @param seed fixes the scatter.
 */
@Composable
fun ConfettiBurst(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    style: ConfettiStyle = ConfettiStyle.RAIN,
    pieceCount: Int = DEFAULT_PIECES,
    seed: Int = remember { Random.nextInt() },
) {
    if (LocalReducedMotion.current || colors.isEmpty()) return

    var target by rememberSaveable { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { target = 1f }

    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = style.durationMillis, easing = LinearEasing),
        label = "confetti",
    )

    val pieces = remember(seed, pieceCount, style) { confettiPieces(seed, pieceCount, style) }

    Canvas(modifier = modifier.clearAndSetSemantics { }) {
        pieces.forEachIndexed { index, piece ->
            val local = ((progress - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEachIndexed

            val position = when (style) {
                ConfettiStyle.RAIN -> rainOffset(piece, local, size)
                ConfettiStyle.BURST -> burstOffset(piece, local, size)
            }

            drawRect(
                color = colors[index.mod(colors.size)],
                topLeft = position,
                size = Size(piece.width, piece.height),
                alpha = ((1f - local) * FADE_GAIN).coerceIn(0f, 1f),
            )
        }
    }
}

/**
 * How the pieces move.
 *
 * @property durationMillis how long the whole burst takes, from the first piece leaving to the last fading out.
 */
enum class ConfettiStyle(val durationMillis: Int) {

    /** Pieces fall from the top edge, staggered, drifting sideways as they go. */
    RAIN(durationMillis = 1_800),

    /** Pieces detonate outward from the centre and are dragged down as they slow. */
    BURST(durationMillis = 1_250),
}

/** Pieces enter along the top and fall, swaying. */
private fun rainOffset(
    piece: ConfettiPiece,
    local: Float,
    size: Size,
): Offset =
    Offset(
        x = size.width * piece.origin + sin(local * piece.wobble * TAU) * SWAY_PIXELS,
        y = size.height * local * piece.reach,
    )

/** Pieces leave the centre along their own heading, decelerating, with gravity taking over late. */
private fun burstOffset(
    piece: ConfettiPiece,
    local: Float,
    size: Size,
): Offset {
    val travelled = piece.reach * local.toDouble().pow(BURST_DECELERATION).toFloat()
    val heading = piece.origin * TAU

    return Offset(
        x = size.width / 2f + cos(heading) * size.width / 2f * BURST_REACH * travelled,
        y = size.height / 2f + sin(heading) * size.height / 2f * BURST_REACH * travelled +
            local * local * size.height * BURST_GRAVITY,
    )
}

/**
 * One piece's fixed properties, read differently by the two styles.
 *
 * @property origin where it comes from: a fraction of the width for [ConfettiStyle.RAIN], a fraction of a full turn for
 *   [ConfettiStyle.BURST].
 * @property delay how far into the burst it sets off.
 * @property reach how far it gets.
 * @property wobble how much it sways.
 */
private data class ConfettiPiece(
    val origin: Float,
    val delay: Float,
    val reach: Float,
    val wobble: Float,
    val width: Float,
    val height: Float,
)

private fun confettiPieces(
    seed: Int,
    count: Int,
    style: ConfettiStyle,
): List<ConfettiPiece> {
    val random = Random(seed)
    val minimumReach = if (style == ConfettiStyle.RAIN) MIN_FALL else MIN_THROW
    return List(count) {
        ConfettiPiece(
            origin = random.nextFloat(),
            delay = random.nextFloat() * style.maxDelay,
            reach = minimumReach + random.nextFloat() * (1f - minimumReach),
            wobble = MIN_WOBBLE + random.nextFloat() * (MAX_WOBBLE - MIN_WOBBLE),
            width = MIN_PIECE + random.nextFloat() * (MAX_PIECE - MIN_PIECE),
            height = MIN_PIECE + random.nextFloat() * (MAX_PIECE - MIN_PIECE),
        )
    }
}

/** The latest a piece may set off, as a fraction of the burst. */
private val ConfettiStyle.maxDelay: Float
    get() = when (this) {
        ConfettiStyle.RAIN -> 0.35f
        ConfettiStyle.BURST -> 0.08f
    }

private const val DEFAULT_PIECES = 40

/** The shallowest fall, as a fraction of the canvas: no piece stops in the top half. */
private const val MIN_FALL = 0.6f

/** The shortest throw. */
private const val MIN_THROW = 0.45f

/** How far the furthest piece is thrown, as a multiple of each half-extent. */
private const val BURST_REACH = 1.1f

/** Below one. */
private const val BURST_DECELERATION = 0.55

/** How far gravity drags a piece by the end, as a fraction of the canvas height. */
private const val BURST_GRAVITY = 0.35f

private const val MIN_WOBBLE = 0.5f
private const val MAX_WOBBLE = 2.5f
private const val SWAY_PIXELS = 14f

private const val MIN_PIECE = 6f
private const val MAX_PIECE = 13f

/** Holds a piece at full opacity for the first stretch. */
private const val FADE_GAIN = 2.2f

private const val TAU = 6.2831855f
