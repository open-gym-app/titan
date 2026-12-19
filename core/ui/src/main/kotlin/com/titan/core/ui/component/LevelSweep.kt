package com.titan.core.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.titan.core.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

/**
 * A level bar swept through every threshold a session crossed, one at a time.
 *
 * @param fromLevel the level held before the session.
 * @param fromFraction how far into [fromLevel] the user stood, `0f..1f`.
 * @param toLevel the level held after.
 * @param toFraction how far into [toLevel] the user now stands.
 */
@Composable
fun rememberLevelSweep(
    fromLevel: Int,
    fromFraction: Float,
    toLevel: Int,
    toFraction: Float,
): LevelSweep {
    val reducedMotion = LocalReducedMotion.current
    val crossingCount = (toLevel - fromLevel).coerceAtLeast(0)

    var level by rememberSaveable { mutableIntStateOf(if (reducedMotion) toLevel else fromLevel) }
    var crossings by rememberSaveable { mutableIntStateOf(0) }

    var played by rememberSaveable { mutableStateOf(reducedMotion) }

    val fraction = remember {
        Animatable(
            when {
                reducedMotion -> toFraction.coerceIn(0f, 1f)
                crossings > 0 -> 0f
                else -> fromFraction.coerceIn(0f, 1f)
            },
        )
    }

    LaunchedEffect(fromLevel, toLevel, reducedMotion) {
        if (played) {
            level = toLevel
            fraction.snapTo(toFraction.coerceIn(0f, 1f))
            return@LaunchedEffect
        }

        var step = crossings
        while (step < crossingCount) {
            fraction.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = SWEEP_MILLIS, easing = ArriveAtThreshold),
            )
            delay(HOLD_MILLIS.toLong())
            step += 1
            level = fromLevel + step
            crossings = step
            fraction.snapTo(0f)
        }

        fraction.animateTo(
            targetValue = toFraction.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = SETTLE_MILLIS, easing = LinearOutSlowInEasing),
        )
        played = true
    }

    return remember(level, crossings) {
        LevelSweep(
            level = level,
            crossings = crossings,
            ceremony = LevelCeremony.of(level),
            fraction = fraction.asState(),
        )
    }
}

/**
 * Where the bar is, which level it is counting into, and how many thresholds have gone by.
 *
 * @property level the level currently on screen, which climbs as the sweep passes thresholds.
 * @property crossings how many have been passed so far.
 * @property ceremony how much noise [level] is worth.
 * @property fraction how full the bar is, `0f..1f`.
 */
@Stable
class LevelSweep(
    val level: Int,
    val crossings: Int,
    val ceremony: LevelCeremony,
    val fraction: State<Float>,
)

/** How a sweep arrives at a threshold: quickly at first, then very slowly over the last stretch. */
private val ArriveAtThreshold = CubicBezierEasing(0.1f, 0.85f, 0.15f, 1f)

/** How long one full sweep takes. */
private const val SWEEP_MILLIS = 620

/** The beat held at full before the level ticks over. */
private const val HOLD_MILLIS = 260

/** The last, shorter run into wherever the user actually stands. */
private const val SETTLE_MILLIS = 520
