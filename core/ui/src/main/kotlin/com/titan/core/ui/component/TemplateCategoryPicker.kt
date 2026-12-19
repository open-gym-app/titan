package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * What a template trains, as one choice out of six.
 *
 * @param selected the current category, or null for a template that has none.
 * @param onSelect the new category, or null for the `None` chip.
 * @param label the eyebrow over the chips.
 */
@Composable
fun TemplateCategoryPicker(
    selected: TemplateCategory?,
    onSelect: (TemplateCategory?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = stringResource(R.string.template_category_label),
) {
    ChipSection(label = label, modifier = modifier) {
        TitanFilterChip(
            label = stringResource(R.string.template_category_none),
            selected = selected == null,
            onClick = { onSelect(null) },
            enabled = enabled,
        )
        TemplateCategory.entries.forEach { category ->
            TitanFilterChip(
                label = category.label(),
                selected = selected == category,
                onClick = { onSelect(category) },
                enabled = enabled,
            )
        }
    }
}

// Previews

@Preview(name = "Template category picker", widthDp = 360)
@Composable
fun TemplateCategoryPickerPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TemplateCategoryPickerCatalogue()
    }
}

@Preview(name = "Template category picker, dark", widthDp = 360)
@Composable
fun TemplateCategoryPickerDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TemplateCategoryPickerCatalogue()
    }
}

@Composable
private fun TemplateCategoryPickerCatalogue() {
    var selected by remember { mutableStateOf<TemplateCategory?>(TemplateCategory.STRENGTH) }

    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        TemplateCategoryPicker(selected = selected, onSelect = { selected = it })
        TemplateCategoryPicker(selected = null, onSelect = {}, enabled = false)
    }
}
