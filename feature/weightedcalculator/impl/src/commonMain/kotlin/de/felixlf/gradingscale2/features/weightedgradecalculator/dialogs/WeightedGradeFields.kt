package de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_grade_name
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_percentage
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_points
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_quick_cd
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_range
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_range_single
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_total_points
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog.WeightedGradeDialogUIState
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog.WeightedGradeRange
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.CalculatorTextField
import de.felixlf.gradingscale2.uicomponents.DropboxSelector
import de.felixlf.gradingscale2.uicomponents.QuickPercentButtons
import de.felixlf.gradingscale2.utils.localizedDecimals
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Body of the dialog for a partial grade: the grade with the range it covers, the percentage with its quick buttons,
 * the points and the weight. The buttons only set, because a partial grade always has a percentage.
 */
@Composable
internal fun WeightedGradeFields(
    uiState: WeightedGradeDialogUIState,
    gradeNames: ImmutableList<String>,
    percentageField: TextFieldState,
    pointsField: TextFieldState,
    totalField: TextFieldState,
    percentageInteractionSource: MutableInteractionSource,
    pointsInteractionSource: MutableInteractionSource,
    totalInteractionSource: MutableInteractionSource,
    onSelectGradeName: (String) -> Unit,
    onQuickPercent: (QuickPercent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        DropboxSelector(
            // The floating label sits above the field's bounds, where the scroll container would cut it.
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = stringResource(Res.string.weighted_grade_dialog_grade_name),
            elements = gradeNames,
            selectedElement = uiState.gradeNameString,
            onSelectElement = onSelectGradeName,
        )
        uiState.gradeRange?.let { GradeRangeLine(it) }
        CalculatorTextField(
            state = percentageField,
            label = stringResource(Res.string.weighted_grade_dialog_percentage),
            interactionSource = percentageInteractionSource,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        QuickPercentButtons(
            selected = uiState.quickPercent,
            contentDescription = { percentText -> stringResource(Res.string.weighted_grade_dialog_quick_cd, percentText) },
            onClick = onQuickPercent,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
        CalculatorTextField(
            state = pointsField,
            label = stringResource(Res.string.weighted_grade_dialog_points),
            interactionSource = pointsInteractionSource,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        CalculatorTextField(
            state = totalField,
            label = stringResource(Res.string.weighted_grade_dialog_total_points),
            interactionSource = totalInteractionSource,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
    }
}

/** Only the numbers are localized: a grade can be called "1.5". */
@Composable
private fun GradeRangeLine(range: WeightedGradeRange) {
    val start = range.startText.localizedDecimals()
    val end = range.endText?.localizedDecimals()
    Text(
        text = if (end == null) {
            stringResource(Res.string.weighted_grade_dialog_range_single, range.gradeName, start)
        } else {
            stringResource(Res.string.weighted_grade_dialog_range, range.gradeName, start, end)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun WeightedGradeFieldsPreview(percentage: Double, darkTheme: Boolean = false, middleName: String = "B") =
    AppTheme(darkTheme = darkTheme) {
        val scale = GradeScale(
            id = "preview",
            gradeScaleName = "Preview",
            totalPoints = 10.0,
            grades = persistentListOf(
                Grade(namedGrade = "A", percentage = 0.85, nameOfScale = "Preview", uuid = "a"),
                Grade(namedGrade = middleName, percentage = 0.7, nameOfScale = "Preview", uuid = "b"),
                Grade(namedGrade = "C", percentage = 0.0, nameOfScale = "Preview", uuid = "c"),
            ),
        )
        val uiState = WeightedGradeDialogUIState(gradeScale = scale, percentage = percentage, weight = 2.0)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            WeightedGradeFields(
                uiState = uiState,
                gradeNames = scale.gradesNamesList,
                percentageField = rememberTextFieldState(uiState.percentageString),
                pointsField = rememberTextFieldState(uiState.relativeWeightString),
                totalField = rememberTextFieldState(uiState.weightString),
                percentageInteractionSource = remember { MutableInteractionSource() },
                pointsInteractionSource = remember { MutableInteractionSource() },
                totalInteractionSource = remember { MutableInteractionSource() },
                onSelectGradeName = {},
                onQuickPercent = {},
                modifier = Modifier.padding(24.dp),
            )
        }
    }

@Preview(widthDp = 390)
@Composable
private fun WeightedGradeFieldsNewGradePreview() = WeightedGradeFieldsPreview(percentage = 1.0)

@Preview(widthDp = 390)
@Composable
private fun WeightedGradeFieldsNewGradeDarkPreview() = WeightedGradeFieldsPreview(percentage = 1.0, darkTheme = true)

@Preview(widthDp = 390)
@Composable
private fun WeightedGradeFieldsMiddleGradePreview() = WeightedGradeFieldsPreview(percentage = 0.75)

@Preview(widthDp = 320)
@Composable
private fun WeightedGradeFieldsLongNamePreview() =
    WeightedGradeFieldsPreview(percentage = 0.75, middleName = "Satisfactory with distinction in the oral part")

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun WeightedGradeFieldsHugeFontPreview() = WeightedGradeFieldsPreview(percentage = 0.0)
