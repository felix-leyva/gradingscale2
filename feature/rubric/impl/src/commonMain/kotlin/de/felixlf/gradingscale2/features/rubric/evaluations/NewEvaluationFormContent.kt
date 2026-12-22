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
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextFieldContent
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Body of "New evaluation" (boards 60 / 66): name, class and why students are not asked for. [nameState] and the choice
 * live in the host, so they survive the switch to New class and back. [selectedClassId] may name a class the options do
 * not hold yet (just created), so "Start grading" asks only for an id, once the list has loaded ([isLoading]: after a
 * restore the chosen class may be gone). While it creates, New class is off too: the form would be replaced under it.
 * A blank name is allowed and marked in the list.
 */
@Composable
internal fun NewEvaluationFormContent(
    nameState: TextFieldState,
    rubricName: String,
    classOptions: ImmutableList<EvaluationClassOption>,
    selectedClassId: String?,
    layout: AdaptiveLayout,
    isLoading: Boolean,
    isCreating: Boolean,
    isClassMenuExpanded: Boolean,
    onClassMenuExpandedChange: (Boolean) -> Unit,
    onSelectClass: (classId: String) -> Unit,
    onNewClass: () -> Unit,
    onStartGrading: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canStart = selectedClassId != null && !isLoading && !isCreating
    val fields: @Composable () -> Unit = {
        LabeledTextFieldContent(
            state = nameState,
            label = stringResource(Res.string.rubric_evaluation_name_field),
            placeholder = stringResource(Res.string.rubric_evaluation_name_placeholder),
            containerColor = MaterialTheme.rubricColors.raisedCard,
        )
        when (layout) {
            AdaptiveLayout.Phone -> EvaluationClassCards(
                options = classOptions,
                selectedClassId = selectedClassId,
                isNewClassEnabled = !isCreating,
                onSelect = onSelectClass,
                onNewClass = onNewClass,
            )
            AdaptiveLayout.Desktop -> EvaluationClassDropdown(
                options = classOptions,
                selectedClassId = selectedClassId,
                isExpanded = isClassMenuExpanded,
                isNewClassEnabled = !isCreating,
                onExpandedChange = onClassMenuExpandedChange,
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
    options: ImmutableList<EvaluationClassOption> = NewEvaluationPreviewData.boardClasses,
    selectedClassId: String? = "9b",
    name: String = "Spanish oral exam",
    isCreating: Boolean = false,
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == AdaptiveLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        NewEvaluationFormContent(
            nameState = rememberTextFieldState(name),
            rubricName = NewEvaluationPreviewData.RUBRIC_NAME,
            classOptions = options,
            selectedClassId = selectedClassId,
            layout = layout,
            isLoading = false,
            isCreating = isCreating,
            isClassMenuExpanded = false,
            onClassMenuExpandedChange = {},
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
private fun NewEvaluationFormPhoneNothingChosenPreview() =
    NewEvaluationFormPreview(darkTheme = false, layout = AdaptiveLayout.Phone, selectedClassId = null, name = "")

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun NewEvaluationFormPhoneCreatingPreview() =
    NewEvaluationFormPreview(darkTheme = false, layout = AdaptiveLayout.Phone, isCreating = true)

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun NewEvaluationFormPhoneHugeFontPreview() = NewEvaluationFormPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    options = NewEvaluationPreviewData.markedClasses,
    selectedClassId = NewEvaluationPreviewData.LONG_NAME,
)

@Preview(widthDp = 560)
@Composable
private fun NewEvaluationFormDesktopLightPreview() = NewEvaluationFormPreview(darkTheme = false, layout = AdaptiveLayout.Desktop)

@Preview(widthDp = 560)
@Composable
private fun NewEvaluationFormDesktopDarkPreview() = NewEvaluationFormPreview(darkTheme = true, layout = AdaptiveLayout.Desktop)
