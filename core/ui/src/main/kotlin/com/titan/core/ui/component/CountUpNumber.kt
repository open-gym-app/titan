package com.titan.core.ui.component

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.LocalReducedMotion

/**
 * A whole number that counts up to [value] the first time it is drawn.
 *
 * @param value what to count to.
 * @param contentDescription what a screen reader says.
 * @param format how the figure is rendered.
 */
@Composable
fun CountUpNumber(
    value: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    format: (Int) -> String = ::formatCount,
) {
    val reducedMotion = LocalReducedMotion.current

    var target by rememberSaveable { mutableIntStateOf(if (reducedMotion) value else 0) }
    LaunchedEffect(value, reducedMotion) { target = value }

    val shown by animateIntAsState(
        targetValue = target,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else COUNT_MILLIS,
            easing = LinearOutSlowInEasing,
        ),
        label = "xp-count",
    )

    Text(
        text = format(shown),
        style = style,
        color = color,
        maxLines = 1,
        modifier = modifier.clearAndSetSemantics { this.contentDescription = contentDescription },
    )
}

/** How long the count takes. */
private const val COUNT_MILLIS = 900
