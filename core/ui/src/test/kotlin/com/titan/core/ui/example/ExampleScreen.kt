package com.titan.core.ui.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme

/** The state [ExampleScreen] renders. */
data class ExampleUiState(
    val title: String,
    val items: List<String>,
)

sealed interface ExampleEvent {
    data class ItemClicked(val item: String) : ExampleEvent
    data object RefreshClicked : ExampleEvent
}

const val EXAMPLE_EMPTY_MESSAGE = "Nothing logged yet"

/** The template every screen test in this repository is copied from. */
@Composable
fun ExampleScreen(
    state: ExampleUiState,
    onEvent: (ExampleEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = state.title, style = MaterialTheme.typography.titleLarge)

            if (state.items.isEmpty()) {
                Text(
                    text = EXAMPLE_EMPTY_MESSAGE,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                state.items.forEach { item ->
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MIN_TOUCH_TARGET)
                            .clickable { onEvent(ExampleEvent.ItemClicked(item)) }
                            .padding(vertical = 8.dp),
                    )
                }
            }

            Button(
                onClick = { onEvent(ExampleEvent.RefreshClicked) },
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text("Refresh")
            }
        }
    }
}

/** One preview per interesting state, each wrapped in [TitanTheme]. */
@Preview(name = "Example screen", showBackground = true)
@Composable
fun ExampleScreenPreview() {
    TitanTheme {
        ExampleScreen(
            state = ExampleUiState(title = "Push day", items = listOf("Bench press", "Overhead press")),
            onEvent = {},
        )
    }
}

@Preview(name = "Example screen - empty", showBackground = true)
@Composable
fun ExampleScreenEmptyPreview() {
    TitanTheme {
        ExampleScreen(
            state = ExampleUiState(title = "Push day", items = emptyList()),
            onEvent = {},
        )
    }
}
