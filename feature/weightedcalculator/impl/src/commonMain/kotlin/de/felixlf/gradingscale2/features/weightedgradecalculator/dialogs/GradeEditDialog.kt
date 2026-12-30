package de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_cancel
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_delete
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_save
import de.felixlf.gradingscale2.core.ui.resources.weighted_grade_dialog_title
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog.WeightedGradeDialogCommand
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog.WeightedGradeDialogUIState
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import de.felixlf.gradingscale2.utils.gradedPercentText
import de.felixlf.gradingscale2.utils.textFieldManager
import de.felixlf.gradingscale2.utils.withDecimalSeparator
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeEditDialog(
    grade: WeightedGrade,
    gradeScale: GradeScale,
    onSave: (WeightedGrade) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    isNewGrade: Boolean = false,
) {
    val viewModel = dialogScopedViewModel<WeightedGradeDialogViewModelWithEvents>()
    val uiState by viewModel.uiState.collectAsState()
    var hasSubmitted by remember(grade.uuid) { mutableStateOf(false) }
    // Points a quick button wrote into the field: sent back, "0" would count as 0.01 and a rounded total would raise it.
    var quickPoints by remember(grade.uuid) { mutableStateOf<String?>(null) }
    val decimalSeparator = LocalDecimalSeparator.current

    LaunchedEffect(grade, gradeScale) {
        viewModel.sendCommand(
            WeightedGradeDialogCommand.Init(
                gradeScale = gradeScale,
                weightedGrade = grade,
            ),
        )
    }

    // Focus lets a field keep what is being typed and show it as the app renders it once left.
    val percentageInteractionSource = remember { MutableInteractionSource() }
    val pointsInteractionSource = remember { MutableInteractionSource() }
    val isPercentageFocused by percentageInteractionSource.collectIsFocusedAsState()
    val isPointsFocused by pointsInteractionSource.collectIsFocusedAsState()

    // Once the state shows other points, the same number typed by hand is an edit again.
    LaunchedEffect(uiState.relativeWeightString) {
        if (uiState.relativeWeightString.withDecimalSeparator(decimalSeparator) != quickPoints) quickPoints = null
    }

    val percentageTextField = textFieldManager(
        externalFieldValue = uiState.percentageString,
        delay = 0L,
        isNumeric = true,
        isFocused = isPercentageFocused,
        settleOnBlur = true,
    ) {
        viewModel.sendCommand(WeightedGradeDialogCommand.SetPercentage(it))
    }
    val weightTextField = textFieldManager(
        externalFieldValue = uiState.weightString,
        delay = 0L,
        isNumeric = true,
    ) {
        viewModel.sendCommand(WeightedGradeDialogCommand.SetWeight(it))
    }
    val relativeWeightTextField = textFieldManager(
        externalFieldValue = uiState.relativeWeightString,
        delay = 0L,
        isNumeric = true,
        isFocused = isPointsFocused,
        settleOnBlur = true,
    ) {
        if (it != quickPoints) {
            quickPoints = null
            viewModel.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight(it))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.weighted_grade_dialog_title)) },
        text = {
            WeightedGradeFields(
                uiState = uiState,
                gradeNames = gradeScale.gradesNamesList,
                percentageField = percentageTextField,
                pointsField = relativeWeightTextField,
                totalField = weightTextField,
                percentageInteractionSource = percentageInteractionSource,
                pointsInteractionSource = pointsInteractionSource,
                onSelectGradeName = { viewModel.sendCommand(WeightedGradeDialogCommand.SelectGradeName(it)) },
                onQuickPercent = { percent ->
                    val text = percent.fraction.gradedPercentText()
                    val points = uiState.copy(percentage = percent.fraction).relativeWeightString
                        .withDecimalSeparator(decimalSeparator)
                    // The state may not change (field cleared at 100%) or change by an echo's width (99.995 typed), and
                    // then the text field manager leaves a field as it is.
                    percentageTextField.setTextAndPlaceCursorAtEnd(text)
                    if (relativeWeightTextField.text.toString() != points) {
                        quickPoints = points
                        relativeWeightTextField.setTextAndPlaceCursorAtEnd(points)
                    }
                    viewModel.sendCommand(WeightedGradeDialogCommand.SetPercentage(text))
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!hasSubmitted) {
                        hasSubmitted = true
                        onSave(resolveWeightedGradeForSave(uiState = uiState, fallbackGrade = grade))
                    }
                },
            ) {
                Text(
                    text = stringResource(Res.string.weighted_grade_dialog_save),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.weighted_grade_dialog_cancel))
            }

            if (!isNewGrade) {
                Column {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        content = {
                            Text(
                                text = stringResource(Res.string.weighted_grade_dialog_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                    )
                }
            }
        },
    )
}

internal fun resolveWeightedGradeForSave(
    uiState: WeightedGradeDialogUIState,
    fallbackGrade: WeightedGrade,
): WeightedGrade {
    val safePercentage = (uiState.percentage ?: fallbackGrade.percentage)
        .takeIf { it.isFinite() }
        ?.coerceIn(0.0, 1.0)
        ?: fallbackGrade.percentage.coerceIn(0.0, 1.0)
    val safeWeight = (uiState.weight ?: fallbackGrade.weight)
        .takeIf { it.isFinite() && it >= 0.01 }
        ?: fallbackGrade.weight.takeIf { it.isFinite() && it >= 0.01 }
        ?: 1.0
    return WeightedGrade(
        percentage = safePercentage,
        weight = safeWeight,
        uuid = fallbackGrade.uuid,
    )
}
