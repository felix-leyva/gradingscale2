package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_details_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.ModalFormLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextFieldContent
import org.jetbrains.compose.resources.stringResource

/**
 * "Evaluation details" behind the pencil: the name and "Delete evaluation", in the sheet / dialog body look. The class
 * is not offered: it cannot be changed, and its name is edited in Classes. The host owns [nameState], because sheet and
 * dialog are two windows and this body starts again when the layout changes. [onSubmit] receives the raw text, the use
 * case trims. A blank name is allowed and only marked on the list (OQ-12), so the primary button is disabled only while
 * [isBusy].
 */
@Composable
internal fun EvaluationDetailsContent(
    nameState: TextFieldState,
    layout: CriteriaTreeLayout,
    onSubmit: (name: String) -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
) {
    ModalFormLayout(
        title = stringResource(Res.string.rubric_evaluation_details_title),
        layout = layout,
        primaryLabel = stringResource(Res.string.rubric_evaluation_save),
        primaryEnabled = !isBusy,
        onPrimary = { onSubmit(nameState.text.toString()) },
        onCancel = onCancel,
        destructiveLabel = stringResource(Res.string.rubric_evaluation_delete),
        onDestructive = onDelete,
        modifier = modifier,
    ) {
        LabeledTextFieldContent(
            state = nameState,
            label = stringResource(Res.string.rubric_evaluation_name_label),
            placeholder = stringResource(Res.string.rubric_evaluation_name_placeholder),
        )
    }
}

@Composable
private fun EvaluationDetailsContentPreview(darkTheme: Boolean, layout: CriteriaTreeLayout, name: String = "Spanish oral exam") =
    AppTheme(darkTheme = darkTheme) {
        val colorScheme = MaterialTheme.colorScheme
        Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
            EvaluationDetailsContent(
                nameState = rememberTextFieldState(name),
                layout = layout,
                onSubmit = {},
                onCancel = {},
                onDelete = {},
            )
        }
    }

@Preview(widthDp = 320)
@Composable
private fun EvaluationDetailsNoNamePhoneLightPreview() =
    EvaluationDetailsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, name = "")

@Preview(widthDp = 320)
@Composable
private fun EvaluationDetailsPhoneDarkPreview() = EvaluationDetailsContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 440)
@Composable
private fun EvaluationDetailsDesktopLightPreview() = EvaluationDetailsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 440)
@Composable
private fun EvaluationDetailsDesktopDarkPreview() = EvaluationDetailsContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationDetailsHugeFontPreview() = EvaluationDetailsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone)
