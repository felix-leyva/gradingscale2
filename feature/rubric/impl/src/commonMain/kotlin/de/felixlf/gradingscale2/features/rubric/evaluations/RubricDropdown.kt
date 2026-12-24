package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_choose_rubric
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_no_rubrics
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_no_usable_rubrics
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_rubric_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_rubric_option
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationRubricOption
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Rubric of a new evaluation that is not started from a rubric, on both layouts; says what to do when there is none. */
@Composable
internal fun RubricDropdown(
    options: ImmutableList<EvaluationRubricOption>,
    hasSavedRubrics: Boolean,
    selectedRubricId: String?,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (rubricId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = options.firstOrNull { it.rubricId == selectedRubricId }
    FormDropdown(
        label = stringResource(Res.string.rubric_evaluation_rubric_label),
        value = selected?.let { rubricOptionText(it) },
        placeholder = stringResource(Res.string.rubric_evaluation_choose_rubric),
        supportingText = if (options.isEmpty()) noOptionsText(hasSavedRubrics) else null,
        isExpanded = isExpanded && options.isNotEmpty(),
        onExpandedChange = onExpandedChange,
        modifier = modifier,
        valueColor = rubricNameColor(selected),
    ) {
        RubricMenuItems(
            options = options,
            onSelect = {
                onSelect(it)
                onExpandedChange(false)
            },
        )
    }
}

@Composable
private fun noOptionsText(hasSavedRubrics: Boolean): String =
    stringResource(if (hasSavedRubrics) Res.string.rubric_evaluation_no_usable_rubrics else Res.string.rubric_evaluation_no_rubrics)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RubricMenuItems(options: ImmutableList<EvaluationRubricOption>, onSelect: (rubricId: String) -> Unit) {
    options.forEach { option ->
        DropdownMenuItem(
            text = { Text(text = rubricOptionText(option), style = MaterialTheme.typography.bodyLarge, color = rubricNameColor(option)) },
            onClick = { onSelect(option.rubricId) },
            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
        )
    }
}

/** "Oral exam · Spanish"; without a subject only the name. */
@Composable
private fun rubricOptionText(option: EvaluationRubricOption): String {
    val name = nameOrMissing(option.name)
    return if (option.subject.isNullOrBlank()) name else stringResource(Res.string.rubric_evaluation_rubric_option, name, option.subject)
}

@Composable
private fun rubricNameColor(option: EvaluationRubricOption?): Color =
    if (option?.isNameMissing == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

@Composable
private fun RubricDropdownPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(24.dp)) {
            listOf(null, NewEvaluationPreviewData.rubrics.first().rubricId).forEach { selectedRubricId ->
                RubricDropdown(NewEvaluationPreviewData.rubrics, true, selectedRubricId, isExpanded = false, {}, onSelect = {})
            }
            listOf(false, true).forEach { hasSavedRubrics ->
                RubricDropdown(persistentListOf(), hasSavedRubrics, selectedRubricId = null, isExpanded = false, {}, onSelect = {})
            }
            RubricMenuItems(NewEvaluationPreviewData.rubrics, onSelect = {})
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun RubricDropdownLightPreview() = RubricDropdownPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun RubricDropdownDarkPreview() = RubricDropdownPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun RubricDropdownHugeFontPreview() = RubricDropdownPreview(darkTheme = false)
