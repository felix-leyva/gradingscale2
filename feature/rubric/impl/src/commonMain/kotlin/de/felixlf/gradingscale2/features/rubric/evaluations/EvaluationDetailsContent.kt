package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_create
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_details_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_group_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_group_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_new_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.ModalFormLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextFieldContent
import org.jetbrains.compose.resources.stringResource

/**
 * Name + "Class or group" form (OQ-4 A), in the sheet / dialog body look. The fields own their text state (a permitted
 * UI-mechanics remember); [onSubmit] receives the raw text, the UIModel trims. A blank name is allowed and only marked
 * on the list (OQ-12), so the primary button is disabled only while [isBusy]. Edit mode adds "Delete evaluation".
 */
@Composable
internal fun EvaluationDetailsContent(
    mode: EvaluationDetailsMode,
    initialName: String,
    initialGroupName: String,
    layout: CriteriaTreeLayout,
    onSubmit: (name: String, groupName: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
    onDelete: () -> Unit = {},
) {
    val nameState = rememberTextFieldState(initialName)
    val groupState = rememberTextFieldState(initialGroupName)
    val isCreate = mode == EvaluationDetailsMode.Create
    ModalFormLayout(
        title = stringResource(if (isCreate) Res.string.rubric_evaluation_new_title else Res.string.rubric_evaluation_details_title),
        layout = layout,
        primaryLabel = stringResource(if (isCreate) Res.string.rubric_evaluation_create else Res.string.rubric_evaluation_save),
        primaryEnabled = !isBusy,
        onPrimary = { onSubmit(nameState.text.toString(), groupState.text.toString()) },
        onCancel = onCancel,
        destructiveLabel = if (isCreate) null else stringResource(Res.string.rubric_evaluation_delete),
        onDestructive = onDelete,
        modifier = modifier,
    ) {
        LabeledTextFieldContent(
            state = nameState,
            label = stringResource(Res.string.rubric_evaluation_name_label),
            placeholder = stringResource(Res.string.rubric_evaluation_name_placeholder),
        )
        LabeledTextFieldContent(
            state = groupState,
            label = stringResource(Res.string.rubric_evaluation_group_label),
            placeholder = stringResource(Res.string.rubric_evaluation_group_placeholder),
        )
    }
}

@Composable
private fun EvaluationDetailsContentPreview(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    mode: EvaluationDetailsMode,
    name: String = "",
    groupName: String = "",
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        EvaluationDetailsContent(
            mode = mode,
            initialName = name,
            initialGroupName = groupName,
            layout = layout,
            onSubmit = { _, _ -> },
            onCancel = {},
        )
    }
}

@Preview(widthDp = 320)
@Composable
private fun EvaluationDetailsCreatePhoneLightPreview() =
    EvaluationDetailsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, mode = EvaluationDetailsMode.Create)

@Preview(widthDp = 320)
@Composable
private fun EvaluationDetailsCreatePhoneDarkPreview() =
    EvaluationDetailsContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, mode = EvaluationDetailsMode.Create)

@Preview(widthDp = 440)
@Composable
private fun EvaluationDetailsEditDesktopLightPreview() = EvaluationDetailsContentPreview(
    darkTheme = false,
    layout = CriteriaTreeLayout.Desktop,
    mode = EvaluationDetailsMode.Edit,
    name = "Spanish oral exam",
    groupName = "9b",
)

@Preview(widthDp = 440)
@Composable
private fun EvaluationDetailsEditDesktopDarkPreview() = EvaluationDetailsContentPreview(
    darkTheme = true,
    layout = CriteriaTreeLayout.Desktop,
    mode = EvaluationDetailsMode.Edit,
    name = "Spanish oral exam",
    groupName = "9b",
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationDetailsEditLargeFontPreview() = EvaluationDetailsContentPreview(
    darkTheme = false,
    layout = CriteriaTreeLayout.Phone,
    mode = EvaluationDetailsMode.Edit,
    name = "Spanish oral exam",
    groupName = "9b",
)
