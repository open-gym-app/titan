package com.titan.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.format.is24HourClock
import com.titan.core.ui.theme.TitanTheme
import java.time.LocalTime

/**
 * A time of day, picked on a clock face.
 *
 * @param time the time to open on.
 * @param title what the dialog is asking for.
 * @param onConfirm Save was pressed, with what the dial reads.
 * @param onDismiss cancelled — a tap outside, Cancel, or back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    time: LocalTime,
    title: String,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTimePickerState(
        initialHour = time.hour,
        initialMinute = time.minute,
        is24Hour = is24HourClock(),
    )

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(text = stringResource(R.string.time_picker_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.time_picker_cancel))
            }
        },
    )
}

// Previews

/** The time the 24-hour preview shows. */
private val EVENING = LocalTime.of(18, 0)

/** A half-hour. */
private val EARLY_MORNING = LocalTime.of(6, 30)

@Preview(name = "Time picker")
@Composable
fun TimePickerDialogPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TimePickerDialog(
            time = EVENING,
            title = "Reminder time",
            onConfirm = {},
            onDismiss = {},
            modifier = Modifier.padding(TitanTheme.spacing.screen),
        )
    }
}

@Preview(name = "Time picker, dark")
@Composable
fun TimePickerDialogDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TimePickerDialog(
            time = EARLY_MORNING,
            title = "Reminder time",
            onConfirm = {},
            onDismiss = {},
            modifier = Modifier.padding(TitanTheme.spacing.screen),
        )
    }
}
