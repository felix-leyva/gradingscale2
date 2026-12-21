package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_new_copy_label
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.metaPairText
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Desktop "Copy the students of" (board 64): a read-only field "9b · 6 students" opening the class menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CopySourceDropdown(
    sources: ImmutableList<CopySourceOption>,
    selectedClassId: String?,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (classId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = sources.firstOrNull { it.classId == selectedClassId }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(Res.string.classes_new_copy_label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = onExpandedChange) {
            OutlinedTextField(
                value = selected?.let { sourceLabel(it) }.orEmpty(),
                onValueChange = {},
                readOnly = true,
                singleLine = false,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) },
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                    unfocusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                    focusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                ),
                modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { onExpandedChange(false) }) {
                sources.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text = sourceLabel(option), style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            onSelect(option.classId)
                            onExpandedChange(false)
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
    }
}

@Composable
private fun sourceLabel(option: CopySourceOption): String = metaPairText(nameOrMissing(option.name), copySourceCountText(option))

@Composable
private fun CopySourceDropdownPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        CopySourceDropdown(
            sources = ClassesPreviewData.copySources,
            selectedClassId = "9b",
            isExpanded = false,
            onExpandedChange = {},
            onSelect = {},
            modifier = Modifier.padding(24.dp),
        )
    }
}

@Preview(widthDp = 560)
@Composable
private fun CopySourceDropdownLightPreview() = CopySourceDropdownPreview(darkTheme = false)

@Preview(widthDp = 560)
@Composable
private fun CopySourceDropdownDarkPreview() = CopySourceDropdownPreview(darkTheme = true)
