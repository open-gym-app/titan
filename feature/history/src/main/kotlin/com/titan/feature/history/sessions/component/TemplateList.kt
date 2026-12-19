package com.titan.feature.history.sessions.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.TemplateRow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.sessions.SessionsEvent
import com.titan.feature.history.sessions.SessionsUiState

/**
 * The saved templates.
 *
 * @param onTemplateClick open a template's editor.
 * @param onNewTemplate open the same editor on nothing.
 */
@Composable
internal fun TemplateList(
    state: SessionsUiState,
    listState: LazyListState,
    onEvent: (SessionsEvent) -> Unit,
    onTemplateClick: (templateId: Long) -> Unit,
    onNewTemplate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = TitanTheme.spacing.screen),
    ) {
        if (state.templates.isEmpty()) {
            if (!state.isLoadingTemplates) {
                item(key = EMPTY_KEY) { TemplatesEmptyState(onNewTemplate = onNewTemplate) }
            }
            return@LazyColumn
        }

        item(key = HEADER_KEY) {
            Spacer(modifier = Modifier.height(TitanTheme.spacing.section))
        }

        item(key = LIST_KEY) {
            TitanCard {
                state.templates.forEachIndexed { index, summary ->
                    if (index > 0) HairlineDivider()
                    TemplateRow(
                        summary = summary,
                        onClick = { onTemplateClick(summary.template.id) },
                        trailing = { TemplateMenu(summary = summary, onEvent = onEvent) },
                    )
                }
            }
        }

        item(key = FOOTER_KEY) {
            Spacer(modifier = Modifier.height(TitanTheme.spacing.section))
        }
    }
}

/** The ⋮ on a template row, and what is under it. */
@Composable
private fun TemplateMenu(
    summary: TemplateSummary,
    onEvent: (SessionsEvent) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val templateId = summary.template.id
    val copyName = stringResource(R.string.sessions_template_copy_name, summary.template.name)

    IconButton(onClick = { expanded = true }, modifier = Modifier.size(MENU_SIZE)) {
        Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = stringResource(
                R.string.sessions_template_actions,
                summary.template.name,
            ),
            modifier = Modifier.size(MENU_GLYPH_SIZE),
        )
    }

    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.sessions_template_rename)) },
            onClick = {
                expanded = false
                onEvent(SessionsEvent.TemplateRenameRequested(templateId))
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.sessions_template_duplicate)) },
            onClick = {
                expanded = false
                onEvent(SessionsEvent.TemplateDuplicateRequested(templateId, copyName))
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.sessions_template_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = {
                expanded = false
                onEvent(SessionsEvent.TemplateDeleteRequested(templateId))
            },
        )
    }
}

/** What the tab says with nothing in it. */
@Composable
private fun TemplatesEmptyState(
    onNewTemplate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        glyph = stringResource(R.string.sessions_templates_glyph),
        title = stringResource(R.string.sessions_templates_empty_title),
        description = stringResource(R.string.sessions_templates_empty_description),
        actionLabel = stringResource(R.string.sessions_templates_empty_action),
        action = onNewTemplate,
        modifier = modifier,
    )
}

/** The overflow's square, and the glyph in it. */
private val MENU_SIZE: Dp = 36.dp
private val MENU_GLYPH_SIZE: Dp = 18.dp

private const val EMPTY_KEY = "empty"
private const val HEADER_KEY = "header"
private const val LIST_KEY = "templates"
private const val FOOTER_KEY = "footer"
