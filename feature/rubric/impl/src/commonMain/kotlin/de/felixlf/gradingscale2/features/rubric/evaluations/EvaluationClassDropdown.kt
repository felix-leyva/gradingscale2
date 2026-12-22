package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_choose_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_empty_desktop
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_label
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop "Class" (board 66): "9b · 6 students" opening the class menu. The chosen class's students are the field's
 * supporting text, so they are announced with it and wrap instead of being cut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EvaluationClassDropdown(
    options: ImmutableList<EvaluationClassOption>,
    selectedClassId: String?,
    isExpanded: Boolean,
    isNewClassEnabled: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (classId: String) -> Unit,
    onNewClass: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.rubric_evaluation_class_label)
    val selected = options.firstOrNull { it.classId == selectedClassId }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExposedDropdownMenuBox(expanded = isExpanded, onExpandedChange = onExpandedChange) {
            OutlinedTextField(
                value = selected?.let { classOptionText(it) }.orEmpty(),
                onValueChange = {},
                readOnly = true,
                // Not single-line: a long class name wraps instead of being cut (spec §11).
                singleLine = false,
                placeholder = {
                    Text(
                        text = stringResource(Res.string.rubric_evaluation_choose_class),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) },
                supportingText = selected?.let { { Text(text = whoText(it)) } },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = classNameColor(selected)),
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                    unfocusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                    focusedContainerColor = MaterialTheme.rubricColors.raisedCard,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = isExpanded, onDismissRequest = { onExpandedChange(false) }) {
                EvaluationClassMenuItems(
                    options = options,
                    isNewClassEnabled = isNewClassEnabled,
                    onSelect = {
                        onSelect(it)
                        onExpandedChange(false)
                    },
                    onNewClass = {
                        onExpandedChange(false)
                        onNewClass()
                    },
                )
            }
        }
    }
}

@Composable
private fun whoText(option: EvaluationClassOption): String =
    if (option.studentCount == 0) stringResource(Res.string.rubric_evaluation_class_empty_desktop) else classStudentsText(option)

@Composable
private fun EvaluationClassDropdownPreview(darkTheme: Boolean, selectedClassId: String?) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        EvaluationClassDropdown(
            options = NewEvaluationPreviewData.boardClasses,
            selectedClassId = selectedClassId,
            isExpanded = false,
            isNewClassEnabled = true,
            onExpandedChange = {},
            onSelect = {},
            onNewClass = {},
            modifier = Modifier.padding(24.dp),
        )
    }
}

@Preview(widthDp = 560)
@Composable
private fun EvaluationClassDropdownChosenLightPreview() = EvaluationClassDropdownPreview(darkTheme = false, selectedClassId = "9b")

@Preview(widthDp = 560)
@Composable
private fun EvaluationClassDropdownChosenDarkPreview() = EvaluationClassDropdownPreview(darkTheme = true, selectedClassId = "9b")

@Preview(widthDp = 560)
@Composable
private fun EvaluationClassDropdownNothingChosenPreview() = EvaluationClassDropdownPreview(darkTheme = false, selectedClassId = null)

@Preview(widthDp = 560, fontScale = 2f)
@Composable
private fun EvaluationClassDropdownHugeFontPreview() = EvaluationClassDropdownPreview(darkTheme = false, selectedClassId = "9b")
