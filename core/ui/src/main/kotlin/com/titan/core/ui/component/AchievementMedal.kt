package com.titan.core.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.AchievementTier
import com.titan.core.domain.model.AchievementMetric
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.TitanMedalColors
import com.titan.core.ui.theme.TitanTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * A struck medal: a faceted disc on a ribbon, in the metal its milestone is worth.
 *
 * @param tier which metal.
 * @param metric what the milestone counts.
 * @param isUnlocked whether it is held.
 * @param size the medal's box, ribbon included.
 * @param ceremony the strike, when there is one to play.
 */
@Composable
fun AchievementMedal(
    tier: AchievementTier,
    metric: AchievementMetric,
    isUnlocked: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = ACHIEVEMENT_MEDAL_SIZE,
    ceremony: MedalCeremony = NoCeremony,
) {
    val medal = TitanTheme.medal
    val palette = medal.of(tier = tier, isUnlocked = isUnlocked)
    val progress = ceremony.progress

    val entrance = POP_EASING.transform(((progress / POP_SHARE).coerceIn(0f, 1f)))
    val struck = progress >= 1f

    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val radius = this.size.minDimension * DISC_RADIUS_SHARE
            val centre = Offset(x = this.size.width / 2f, y = this.size.height * DISC_CENTRE_Y)

            if (!struck) {
                drawRays(centre = centre, radius = radius, progress = progress, color = palette.face)
                drawShockwave(centre = centre, radius = radius, progress = progress, color = palette.face)
            }

            scale(scale = POP_FLOOR + (1f - POP_FLOOR) * entrance, pivot = centre) {
                rotate(degrees = (1f - entrance) * POP_TURN_DEGREES, pivot = centre) {
                    if (isUnlocked) {
                        drawRibbon(
                            centre = centre,
                            radius = radius,
                            bottom = this.size.height,
                            ribbon = medal.ribbon,
                            shade = medal.ribbonShade,
                        )
                    }
                    drawDisc(centre = centre, radius = radius, palette = palette)
                    if (!struck) {
                        drawShine(centre = centre, radius = radius, progress = progress, color = medal.shine)
                    }
                }
            }
        }

        Icon(
            imageVector = if (isUnlocked) metric.medalGlyph() else Icons.Outlined.Lock,
            contentDescription = null,
            tint = palette.glyph,
            modifier = Modifier
                .size(size * GLYPH_SHARE)
                .offset(y = -size * (HALF - DISC_CENTRE_Y))
                .graphicsLayer(
                    scaleX = POP_FLOOR + (1f - POP_FLOOR) * entrance,
                    scaleY = POP_FLOOR + (1f - POP_FLOOR) * entrance,
                    rotationZ = (1f - entrance) * POP_TURN_DEGREES,
                ),
        )
    }
}

/** The strike: the one-shot animation a medal plays when it is earned, or replayed on demand. */
@Stable
class MedalCeremony internal constructor(
    private val animation: Animatable<Float, *>,
    private val reducedMotion: Boolean,
    plays: State<Int>,
    private val onPlayed: () -> Unit,
) {

    /** How far through the strike, `0f..1f`. */
    val progress: Float get() = animation.value

    /** How many times this medal has been struck in this composition. */
    val plays: Int by plays

    /** Strike it, from the beginning, however far through a previous strike this is. */
    suspend fun play() {
        if (reducedMotion) {
            animation.snapTo(1f)
            return
        }
        onPlayed()
        animation.snapTo(0f)
        animation.animateTo(targetValue = 1f, animationSpec = tween(STRIKE_MILLIS, easing = LinearEasing))
    }
}

/**
 * A ceremony for one medal, optionally struck the moment it is composed.
 *
 * @param autoPlay whether to strike on first composition.
 */
@Composable
fun rememberMedalCeremony(autoPlay: Boolean = false): MedalCeremony {
    val reducedMotion = LocalReducedMotion.current

    var played by rememberSaveable { mutableStateOf(reducedMotion || !autoPlay) }
    val animation = remember { Animatable(if (played) 1f else 0f) }
    val plays = remember { mutableIntStateOf(0) }

    val ceremony = remember(reducedMotion) {
        MedalCeremony(
            animation = animation,
            reducedMotion = reducedMotion,
            plays = plays,
            onPlayed = { plays.intValue++ },
        )
    }

    LaunchedEffect(Unit) {
        if (!played) {
            played = true
            ceremony.play()
        }
    }

    return ceremony
}

/** A ceremony that is over before it starts. */
private val NoCeremony = MedalCeremony(
    animation = Animatable(1f),
    reducedMotion = true,
    plays = mutableIntStateOf(0),
    onPlayed = {},
)

// The drawing

/** The disc: a rim, alternating facets, and a raised centre for the glyph. */
private fun DrawScope.drawDisc(
    centre: Offset,
    radius: Float,
    palette: MedalPalette,
) {
    drawCircle(color = palette.rim, radius = radius, center = centre)

    val faceRadius = radius * FACE_SHARE
    val sweep = FULL_TURN / FACETS
    repeat(FACETS) { facet ->
        val path = Path().apply {
            moveTo(centre.x, centre.y)
            arcTo(
                rect = Rect(center = centre, radius = faceRadius),
                startAngleDegrees = facet * sweep + FACET_OFFSET_DEGREES,
                sweepAngleDegrees = sweep,
                forceMoveTo = false,
            )
            close()
        }
        drawPath(path = path, color = if (facet % 2 == 0) palette.face else palette.edge)
    }

    drawCircle(color = palette.face, radius = radius * CORE_SHARE, center = centre)
    drawCircle(
        color = palette.rim,
        radius = radius * CORE_SHARE,
        center = centre,
        style = Stroke(width = radius * CORE_RING_WIDTH_SHARE),
    )
}

/** The two tails the medal hangs on, drawn behind it. */
private fun DrawScope.drawRibbon(
    centre: Offset,
    radius: Float,
    bottom: Float,
    ribbon: Color,
    shade: Color,
) {
    val notch = (bottom - centre.y) * RIBBON_NOTCH_SHARE

    fun tail(
        innerX: Float,
        outerX: Float,
        footInner: Float,
        footOuter: Float,
    ) = Path().apply {
        moveTo(centre.x + outerX * radius, centre.y)
        lineTo(centre.x + innerX * radius, centre.y)
        lineTo(centre.x + footInner * radius, bottom)
        lineTo(centre.x + (footInner + footOuter) / 2f * radius, bottom - notch)
        lineTo(centre.x + footOuter * radius, bottom)
        close()
    }

    val left = tail(
        innerX = -RIBBON_INNER,
        outerX = -RIBBON_OUTER,
        footInner = -RIBBON_FOOT_INNER,
        footOuter = -RIBBON_FOOT_OUTER,
    )
    val right = tail(
        innerX = RIBBON_INNER,
        outerX = RIBBON_OUTER,
        footInner = RIBBON_FOOT_INNER,
        footOuter = RIBBON_FOOT_OUTER,
    )

    drawPath(path = left, color = shade)
    drawPath(path = right, color = ribbon)
}

/** Spokes of light thrown off as the medal lands, fading as they go. */
private fun DrawScope.drawRays(
    centre: Offset,
    radius: Float,
    progress: Float,
    color: Color,
) {
    val local = ((progress - RAY_START) / RAY_SPAN).coerceIn(0f, 1f)
    if (local <= 0f || local >= 1f) return

    val reach = radius * (RAY_NEAR + (RAY_FAR - RAY_NEAR) * DECELERATE.transform(local))
    val alpha = (1f - local) * RAY_ALPHA
    val width = radius * RAY_WIDTH_SHARE * (1f - local)

    repeat(RAYS) { ray ->
        val heading = (ray.toFloat() / RAYS) * TAU
        val from = Offset(
            x = centre.x + cos(heading) * radius * RAY_INNER,
            y = centre.y + sin(heading) * radius * RAY_INNER,
        )
        val to = Offset(x = centre.x + cos(heading) * reach, y = centre.y + sin(heading) * reach)
        drawLine(color = color, start = from, end = to, strokeWidth = width, alpha = alpha)
    }
}

/** The rings that leave the medal at the strike: expanding circles, thinning as they fade. */
private fun DrawScope.drawShockwave(
    centre: Offset,
    radius: Float,
    progress: Float,
    color: Color,
) {
    repeat(WAVES) { wave ->
        val local = ((progress - WAVE_START - wave * WAVE_STAGGER) / WAVE_SPAN).coerceIn(0f, 1f)
        if (local <= 0f || local >= 1f) return@repeat

        val eased = DECELERATE.transform(local)
        drawCircle(
            color = color,
            radius = radius * (WAVE_NEAR + (WAVE_FAR - WAVE_NEAR) * eased),
            center = centre,
            alpha = (1f - local) * WAVE_ALPHA * (1f - wave * WAVE_FADE_PER_RING),
            style = Stroke(width = radius * WAVE_WIDTH_SHARE * (1f - eased)),
        )
    }
}

/** A band of light crossing the metal once, clipped to the disc. */
private fun DrawScope.drawShine(
    centre: Offset,
    radius: Float,
    progress: Float,
    color: Color,
) {
    val local = ((progress - SHINE_START) / SHINE_SPAN).coerceIn(0f, 1f)
    if (local <= 0f || local >= 1f) return

    val band = radius * SHINE_WIDTH_SHARE
    val travel = radius * (SHINE_FROM + (SHINE_TO - SHINE_FROM) * local)

    clipPath(path = Path().apply { addOval(Rect(center = centre, radius = radius)) }) {
        translate(left = centre.x, top = centre.y) {
            rotate(degrees = SHINE_ANGLE_DEGREES, pivot = Offset.Zero) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, color, Color.Transparent),
                        startX = travel - band,
                        endX = travel + band,
                    ),
                    topLeft = Offset(x = travel - band, y = -radius * SHINE_HEIGHT_SHARE),
                    size = Size(width = band * 2f, height = radius * SHINE_HEIGHT_SHARE * 2f),
                    alpha = (1f - local).coerceAtMost(SHINE_ALPHA_CEILING),
                )
            }
        }
    }
}

/** The metric's mark — the same three-way split the quest board's marks make. */
private fun AchievementMetric.medalGlyph(): ImageVector =
    when (this) {
        AchievementMetric.SESSIONS_FINISHED -> Icons.Outlined.FitnessCenter
        AchievementMetric.STREAK_WEEKS -> Icons.Outlined.LocalFireDepartment
        AchievementMetric.RECORDS_BROKEN -> Icons.Outlined.EmojiEvents
    }

/** One metal's four tones, resolved once. */
private data class MedalPalette(
    val face: Color,
    val edge: Color,
    val rim: Color,
    val glyph: Color,
)

private fun TitanMedalColors.of(
    tier: AchievementTier,
    isUnlocked: Boolean,
): MedalPalette =
    when {
        !isUnlocked -> MedalPalette(face = lockedFace, edge = lockedEdge, rim = lockedRim, glyph = lockedGlyph)

        tier == AchievementTier.GOLD ->
            MedalPalette(face = goldFace, edge = goldEdge, rim = goldRim, glyph = goldGlyph)

        tier == AchievementTier.SILVER ->
            MedalPalette(face = silverFace, edge = silverEdge, rim = silverRim, glyph = silverGlyph)

        else -> MedalPalette(face = bronzeFace, edge = bronzeEdge, rim = bronzeRim, glyph = bronzeGlyph)
    }

/** The medal on a shelf: two rows of three fit a 360dp screen with their names under them. */
val ACHIEVEMENT_MEDAL_SIZE: Dp = 84.dp

/** The one medal a screen is about. */
val ACHIEVEMENT_MEDAL_HERO_SIZE: Dp = 128.dp

/** The medal beside a line of text, where it marks a row. */
val ACHIEVEMENT_MEDAL_COMPACT_SIZE: Dp = 56.dp

/** How long a strike takes, from the disc arriving to the light leaving it. */
private const val STRIKE_MILLIS = 1_100

/** The share of the strike the disc's own arrival takes; the rest is light coming off it. */
private const val POP_SHARE = 0.42f

/** How small the disc starts, and how far it turns on its way in. */
private const val POP_FLOOR = 0.35f
private const val POP_TURN_DEGREES = -38f

/** A back-out curve: past the mark, and settling onto it. */
private val POP_EASING = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** Distance covered early and barely at all late. */
private val DECELERATE = CubicBezierEasing(0.16f, 0.84f, 0.34f, 1f)

private const val DISC_RADIUS_SHARE = 0.36f
private const val DISC_CENTRE_Y = 0.40f
private const val FACE_SHARE = 0.90f
private const val CORE_SHARE = 0.52f
private const val CORE_RING_WIDTH_SHARE = 0.06f
private const val GLYPH_SHARE = 0.26f

/** Twelve facets: enough to read as struck, few enough to stay distinct at shelf size. */
private const val FACETS = 12
private const val FACET_OFFSET_DEGREES = -90f

private const val RIBBON_INNER = 0.16f
private const val RIBBON_OUTER = 0.74f
private const val RIBBON_FOOT_INNER = 0.30f
private const val RIBBON_FOOT_OUTER = 0.98f
private const val RIBBON_NOTCH_SHARE = 0.30f

private const val RAYS = 10
private const val RAY_START = 0.04f
private const val RAY_SPAN = 0.44f
private const val RAY_INNER = 0.62f
private const val RAY_NEAR = 0.80f
private const val RAY_FAR = 1.55f
private const val RAY_WIDTH_SHARE = 0.10f
private const val RAY_ALPHA = 0.85f

/** Two rings: one ripples, two go off. */
private const val WAVES = 2

/** How far behind the first the second ring leaves, as a share of the strike. */
private const val WAVE_STAGGER = 0.10f

/** How much fainter each trailing ring is drawn. */
private const val WAVE_FADE_PER_RING = 0.45f

private const val WAVE_START = 0.10f
private const val WAVE_SPAN = 0.50f
private const val WAVE_NEAR = 0.60f
private const val WAVE_FAR = 1.75f
private const val WAVE_WIDTH_SHARE = 0.18f
private const val WAVE_ALPHA = 0.7f

private const val SHINE_START = 0.36f
private const val SHINE_SPAN = 0.50f
private const val SHINE_FROM = -1.4f
private const val SHINE_TO = 1.4f
private const val SHINE_WIDTH_SHARE = 0.30f
private const val SHINE_HEIGHT_SHARE = 1.6f
private const val SHINE_ANGLE_DEGREES = 24f
private const val SHINE_ALPHA_CEILING = 0.9f

/** The middle of the box, against which the disc's own centre is offset. */
private const val HALF = 0.5f

private const val FULL_TURN = 360f
private const val TAU = 6.2831855f

// Previews

@Preview(name = "Achievement medals")
@Composable
fun AchievementMedalPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MedalRow()
    }
}

@Preview(name = "Achievement medals - dark")
@Composable
fun AchievementMedalDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        MedalRow()
    }
}

@Composable
private fun MedalRow() {
    Box(modifier = Modifier.padding(TitanTheme.spacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            AchievementMedal(
                tier = AchievementTier.GOLD,
                metric = AchievementMetric.SESSIONS_FINISHED,
                isUnlocked = true,
            )
            AchievementMedal(
                tier = AchievementTier.SILVER,
                metric = AchievementMetric.STREAK_WEEKS,
                isUnlocked = true,
            )
            AchievementMedal(
                tier = AchievementTier.BRONZE,
                metric = AchievementMetric.RECORDS_BROKEN,
                isUnlocked = true,
            )
            AchievementMedal(
                tier = AchievementTier.SILVER,
                metric = AchievementMetric.SESSIONS_FINISHED,
                isUnlocked = false,
            )
        }
    }
}
