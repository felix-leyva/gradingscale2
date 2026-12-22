package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_confirm
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriterionSplit
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import org.jetbrains.compose.resources.stringResource

/**
 * Asks before a graded criterion gets its first sub-criterion. Same button as the delete question, because the result
 * is the same for the teacher: grades are deleted and final grades change.
 */
@Composable
internal fun SplitCriterionContent(
    split: CriterionSplit,
    impact: CriterionGradeCount,
    layout: CriteriaTreeLayout,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmContent(
        title = splitCriterionTitle(split),
        body = splitCriterionBody(split, impact),
        confirmLabel = stringResource(Res.string.rubric_editor_delete_confirm),
        layout = layout,
        onConfirm = onConfirm,
        onCancel = onCancel,
        modifier = modifier,
    )
}

@Composable
private fun SplitCriterionContentPreview(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    split: CriterionSplit,
) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        SplitCriterionContent(
            split = split,
            impact = EditRubricPreviewData.executionImpact,
            layout = layout,
            onCancel = {},
            onConfirm = {},
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun SplitCriterionContentPhoneAddLightPreview() =
    SplitCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, split = EditRubricPreviewData.addToExecution)

@Preview(widthDp = 390)
@Composable
private fun SplitCriterionContentPhoneMoveDarkPreview() =
    SplitCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, split = EditRubricPreviewData.moveToExecution)

@Preview(widthDp = 440)
@Composable
private fun SplitCriterionContentDesktopMoveLightPreview() =
    SplitCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, split = EditRubricPreviewData.moveToExecution)

@Preview(widthDp = 440)
@Composable
private fun SplitCriterionContentDesktopAddDarkPreview() =
    SplitCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, split = EditRubricPreviewData.addToExecution)

@Preview(widthDp = 390)
@Composable
private fun SplitCriterionContentBlankNamePreview() =
    SplitCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, split = EditRubricPreviewData.moveBlankToBlank)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SplitCriterionContentPhoneFontScale2Preview() =
    SplitCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, split = EditRubricPreviewData.moveToExecution)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SplitCriterionContentDesktopFontScale2Preview() =
    SplitCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, split = EditRubricPreviewData.moveToExecution)
