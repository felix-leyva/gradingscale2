package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * Label over a field that opens a menu, for the class and the rubric of a new evaluation. [value] null = nothing chosen.
 * The value is not single-line: a long name wraps instead of being cut (spec §11).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FormDropdown(
    label: String,
    value: String?,
    placeholder: String,
    supportingText: String?,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    menuItems: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = onExpandedChange) {
            OutlinedTextField(
                value = value.orEmpty(),
                onValueChange = {},
                readOnly = true,
                singleLine = false,
                placeholder = { Text(text = placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) },
                supportingText = supportingText?.let { { Text(text = it) } },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = valueColor),
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                    unfocusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                    focusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { onExpandedChange(false) }, content = menuItems)
        }
    }
}

@Composable
private fun FormDropdownPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(null, "Oral exam · Spanish").forEach { value ->
                FormDropdown(
                    label = "Rubric",
                    value = value,
                    placeholder = "Choose a rubric",
                    supportingText = value?.let { "Supporting text" },
                    isExpanded = false,
                    onExpandedChange = {},
                    menuItems = {},
                )
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun FormDropdownLightPreview() = FormDropdownPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun FormDropdownDarkPreview() = FormDropdownPreview(darkTheme = true)
