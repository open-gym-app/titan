package com.titan.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * A dialog shaped like Material3's `AlertDialog` — title, body, two buttons — without the one thing that makes
 * `AlertDialog` unusable with a text field in it: sizing itself from its content's intrinsic width.
 *
 * @param title See `AlertDialog`.
 * @param text See `AlertDialog`.
 * @param confirmButton See `AlertDialog`.
 * @param dismissButton See `AlertDialog`.
 * @param shape See `AlertDialog`.
 */
@Composable
fun TitanDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = DIALOG_MARGIN),
            shape = shape,
            color = containerColor,
            tonalElevation = DIALOG_ELEVATION,
        ) {
            Column(modifier = Modifier.padding(DIALOG_PADDING)) {
                if (title != null) {
                    ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                            title()
                        }
                    }
                    Spacer(Modifier.height(TITLE_TO_TEXT_GAP))
                }
                if (text != null) {
                    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        CompositionLocalProvider(LocalContentColor provides textColor) {
                            text()
                        }
                    }
                    Spacer(Modifier.height(TEXT_TO_BUTTONS_GAP))
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    if (dismissButton != null) {
                        dismissButton()
                        Spacer(Modifier.width(BUTTON_GAP))
                    }
                    confirmButton()
                }
            }
        }
    }
}

/** `AlertDialog`'s own default margin from the edge of the window. */
private val DIALOG_MARGIN = 24.dp

/** `AlertDialog`'s own default padding between its border and its content. */
private val DIALOG_PADDING = 24.dp

private val TITLE_TO_TEXT_GAP = 16.dp
private val TEXT_TO_BUTTONS_GAP = 24.dp
private val BUTTON_GAP = 8.dp

/** `AlertDialog`'s own default tonal elevation. */
private val DIALOG_ELEVATION = 6.dp
