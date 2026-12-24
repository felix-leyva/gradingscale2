package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_choose_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_empty_desktop
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_label
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop "Class" (board 66): "9b · 6 students" opening the class menu. The chosen class's students are the field's
 * supporting text, so they are announced with it and wrap instead of being cut.
 */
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
    val selected = options.firstOrNull { it.classId == selectedClassId }
    FormDropdown(
        label = stringResource(Res.string.rubric_evaluation_class_label),
        value = selected?.let { classOptionText(it) },
        placeholder = stringResource(Res.string.rubric_evaluation_choose_class),
        supportingText = selected?.let { whoText(it) },
        isExpanded = isExpanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier,
        valueColor = classNameColor(selected),
    ) {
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
