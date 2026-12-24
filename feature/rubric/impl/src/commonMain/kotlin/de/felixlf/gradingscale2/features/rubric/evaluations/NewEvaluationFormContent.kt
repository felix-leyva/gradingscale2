package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_field
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_placeholder
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextFieldContent
import org.jetbrains.compose.resources.stringResource

/**
 * Body of "New evaluation" (boards 60 / 66): name, the rubric when the form is not for one, class and why students are
 * not asked for. [nameState] and the choices live in the host, so they survive the switch to New class and back. A blank
 * name is allowed and marked in the list.
 */
@Composable
internal fun NewEvaluationFormContent(
    nameState: TextFieldState,
    uiState: NewEvaluationUIState,
    selectedRubricId: String?,
    selectedClassId: String?,
    layout: AdaptiveLayout,
    openMenu: NewEvaluationMenu?,
    onOpenMenuChange: (NewEvaluationMenu?) -> Unit,
    onSelectRubric: (rubricId: String) -> Unit,
    onSelectClass: (classId: String) -> Unit,
    onNewClass: () -> Unit,
    onStartGrading: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rubricName = uiState.fixedRubric?.name
    val canStart = uiState.canCreate(chosenRubricId = selectedRubricId, classId = selectedClassId)
    val fields: @Composable () -> Unit = {
        LabeledTextFieldContent(
            state = nameState,
            label = stringResource(Res.string.rubric_evaluation_name_field),
            placeholder = stringResource(Res.string.rubric_evaluation_name_placeholder),
            containerColor = MaterialTheme.rubricColors.raisedCard,
        )
        if (!uiState.isRubricFixed) {
            RubricDropdown(
                options = uiState.rubricOptions,
                hasSavedRubrics = uiState.hasSavedRubrics,
                selectedRubricId = selectedRubricId,
                isExpanded = openMenu == NewEvaluationMenu.Rubric,
                onExpandedChange = { isOpen -> onOpenMenuChange(NewEvaluationMenu.Rubric.takeIf { isOpen }) },
                onSelect = onSelectRubric,
            )
        }
        when (layout) {
            AdaptiveLayout.Phone -> EvaluationClassCards(
                options = uiState.classOptions,
                selectedClassId = selectedClassId,
                isNewClassEnabled = uiState.isNewClassEnabled,
                onSelect = onSelectClass,
                onNewClass = onNewClass,
            )
            AdaptiveLayout.Desktop -> EvaluationClassDropdown(
                options = uiState.classOptions,
                selectedClassId = selectedClassId,
                isExpanded = openMenu == NewEvaluationMenu.Class,
                isNewClassEnabled = uiState.isNewClassEnabled,
                onExpandedChange = { isOpen -> onOpenMenuChange(NewEvaluationMenu.Class.takeIf { isOpen }) },
                onSelect = onSelectClass,
                onNewClass = onNewClass,
            )
        }
        EvaluationFormNote(layout)
    }
    when (layout) {
        AdaptiveLayout.Phone -> NewEvaluationPhoneForm(rubricName, canStart, onStartGrading, onClose, modifier, fields)
        AdaptiveLayout.Desktop -> NewEvaluationDesktopForm(rubricName, canStart, onStartGrading, onClose, modifier, fields)
    }
}

@Composable
private fun NewEvaluationFormPreview(
    darkTheme: Boolean,
    layout: AdaptiveLayout,
    uiState: NewEvaluationUIState = NewEvaluationPreviewData.fixedRubric(),
    selectedRubricId: String? = null,
    selectedClassId: String? = "9b",
    name: String = "Spanish oral exam",
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == AdaptiveLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        NewEvaluationFormContent(
            nameState = rememberTextFieldState(name),
            uiState = uiState,
            selectedRubricId = selectedRubricId,
            selectedClassId = selectedClassId,
            layout = layout,
            openMenu = null,
            onOpenMenuChange = {},
            onSelectRubric = {},
            onSelectClass = {},
            onNewClass = {},
            onStartGrading = {},
            onClose = {},
        )
    }
}

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun NewEvaluationFormPhoneLightPreview() = NewEvaluationFormPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun NewEvaluationFormPhoneDarkPreview() = NewEvaluationFormPreview(darkTheme = true, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun NewEvaluationFormPhoneNothingChosenPreview() = NewEvaluationFormPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    uiState = NewEvaluationPreviewData.freeRubric(),
    selectedClassId = null,
    name = "",
)

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun NewEvaluationFormPhoneCreatingPreview() = NewEvaluationFormPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    uiState = NewEvaluationPreviewData.fixedRubric().copy(isCreating = true),
)

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun NewEvaluationFormPhoneHugeFontPreview() = NewEvaluationFormPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    uiState = NewEvaluationPreviewData.fixedRubric(NewEvaluationPreviewData.markedClasses),
    selectedClassId = NewEvaluationPreviewData.LONG_NAME,
)

@Preview(widthDp = 560)
@Composable
private fun NewEvaluationFormDesktopLightPreview() = NewEvaluationFormPreview(darkTheme = false, layout = AdaptiveLayout.Desktop)

@Preview(widthDp = 560)
@Composable
private fun NewEvaluationFormDesktopDarkPreview() = NewEvaluationFormPreview(
    darkTheme = true,
    layout = AdaptiveLayout.Desktop,
    uiState = NewEvaluationPreviewData.freeRubric(),
    selectedRubricId = NewEvaluationPreviewData.rubrics.first().rubricId,
)
