package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_rubric
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_rubric_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_title
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * The answer to "Delete rubric": the question, or why it cannot be deleted. One body for both, so the open window changes
 * when an evaluation arrives or goes meanwhile.
 */
@Composable
internal fun DeleteRubricContent(
    rubricName: String,
    evaluationCount: Int,
    layout: CriteriaTreeLayout,
    isConfirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = nameOrMissing(rubricName.trim())
    if (evaluationCount > 0) {
        RubricInUseContent(name, evaluationCount, layout, onClose = onDismiss, modifier)
    } else {
        ConfirmContent(
            title = stringResource(Res.string.rubric_editor_delete_title, name),
            body = stringResource(Res.string.rubric_editor_delete_rubric_body),
            confirmLabel = stringResource(Res.string.rubric_editor_delete_rubric),
            layout = layout,
            onConfirm = onConfirm,
            onCancel = onDismiss,
            modifier = modifier,
            isConfirmEnabled = isConfirmEnabled,
        )
    }
}

@Composable
private fun DeleteRubricContentPreview(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    isConfirmEnabled: Boolean = true,
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    val color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow
    Surface(color = color) {
        DeleteRubricContent(
            rubricName = WizardPreviewData.NAME,
            evaluationCount = 0,
            layout = layout,
            isConfirmEnabled = isConfirmEnabled,
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun DeleteRubricContentPhoneLightPreview() = DeleteRubricContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 390)
@Composable
private fun DeleteRubricContentPhoneBusyDarkPreview() =
    DeleteRubricContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, isConfirmEnabled = false)

@Preview(widthDp = 440)
@Composable
private fun DeleteRubricContentDesktopLightPreview() = DeleteRubricContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 440)
@Composable
private fun DeleteRubricContentDesktopDarkPreview() = DeleteRubricContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop)
