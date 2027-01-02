package com.titan.core.ui.component

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.titan.core.ui.theme.TitanTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A row that is thrown away by dragging it a good way to the left and letting go.
 *
 * Proof: `lists/disabled-row-is-inert`.
 *
 * @param onDelete throw this row away.
 * @param actionLabel what that accessibility action is called, e.g. "Delete set 3".
 * @param rowBackground what the row is drawn on, painted under [content].
 * @param enabled false takes the gesture and the action away and leaves the row exactly as it looks.
 */
@Composable
fun SwipeToDelete(
    onDelete: () -> Unit,
    actionLabel: String,
    modifier: Modifier = Modifier,
    rowBackground: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(0) }
    var springBack by remember { mutableStateOf<Job?>(null) }
    var isReleased by remember { mutableStateOf(false) }

    val isCommitted = width > 0 && -offset >= width * COMMIT_FRACTION

    val deleteAction = CustomAccessibilityAction(actionLabel) {
        onDelete()
        true
    }

    Box(
        modifier = modifier
            .onSizeChanged { width = it.width }
            .semantics { if (enabled) customActions = listOf(deleteAction) },
    ) {
        DeleteTrack(isCommitted = isCommitted, modifier = Modifier.matchParentSize())

        Box(
            modifier = Modifier
                .absoluteOffset { IntOffset(offset.roundToInt(), 0) }
                .background(rowBackground)
                .onRelease { isReleased = it }
                .draggable(
                    state = rememberDraggableState { delta ->
                        offset = (offset + delta).coerceIn(-width.toFloat(), 0f)
                    },
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStarted = { springBack?.cancel() },
                    onDragStopped = {
                        val isThrown = isReleased && width > 0 && -offset >= width * COMMIT_FRACTION
                        if (enabled && isThrown) onDelete()
                        springBack = launch {
                            animate(initialValue = offset, targetValue = 0f) { value, _ ->
                                offset = value
                            }
                        }
                    },
                ),
            content = { content() },
        )
    }
}

/** Tells [onChange], at every touch event, whether it lifted the last finger. A cancelled gesture lifts none. */
private fun Modifier.onRelease(onChange: (Boolean) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                onChange(changes.none { it.pressed } && changes.any { it.changedToUp() })
            }
        }
    }

/** What is under the row while it is being dragged: the error tone, and what will happen. */
@Composable
private fun DeleteTrack(
    isCommitted: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .background(if (isCommitted) scheme.error else scheme.errorContainer)
            .padding(horizontal = TitanTheme.spacing.xxl),
        contentAlignment = AbsoluteAlignment.CenterRight,
    ) {
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = null,
            tint = if (isCommitted) scheme.onError else scheme.onErrorContainer,
        )
    }
}

/** How much of the row has to have gone before letting go deletes it. */
private const val COMMIT_FRACTION = 0.4f
