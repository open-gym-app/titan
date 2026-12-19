package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.titan.core.domain.model.Exercise
import com.titan.core.ui.theme.TitanTheme

/**
 * The photo bundled with an exercise, over the letter it falls back to. A `null` icon is the ordinary case for a
 * user-authored exercise, and it simply leaves the letter showing.
 */
@Composable
fun ExerciseImage(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    size: Dp = ExerciseImageDefaults.LIST_SIZE,
) {
    ExerciseImageBox(
        exercise = exercise,
        letterStyle = TitanTheme.typography.numeric,
        modifier = modifier.size(size),
    )
}

/** The same photo as the banner an exercise's own screen opens with. */
@Composable
fun ExerciseHeroImage(
    exercise: Exercise,
    modifier: Modifier = Modifier,
) {
    ExerciseImageBox(
        exercise = exercise,
        letterStyle = TitanTheme.typography.numericLarge,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ExerciseImageDefaults.HERO_ASPECT_RATIO),
    )
}

/** The letter, and the photo over it. */
@Composable
private fun ExerciseImageBox(
    exercise: Exercise,
    letterStyle: TextStyle,
    modifier: Modifier,
) {
    val shape = MaterialTheme.shapes.extraSmall
    val icon = exercise.icon

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = exercise.initial(),
            style = letterStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics { },
        )
        if (icon != null) {
            AsyncImage(
                model = assetUri(icon),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Sizes the shared exercise components draw the image at. */
object ExerciseImageDefaults {

    /** In a list row: big enough to tell a bench from a squat rack at a glance. */
    val LIST_SIZE: Dp = 44.dp

    /** On a card, where the image sits beside a name, a meta line and a muscle line. */
    val CARD_SIZE: Dp = 60.dp

    /** The banner's shape: 3:2. */
    const val HERO_ASPECT_RATIO = 3f / 2f
}

/** The letter shown when there is no photo. */
internal fun Exercise.initial(): String = name.initialGrapheme()

private fun assetUri(assetPath: String): String = "$ANDROID_ASSET_SCHEME$assetPath"

private const val ANDROID_ASSET_SCHEME = "file:///android_asset/"
