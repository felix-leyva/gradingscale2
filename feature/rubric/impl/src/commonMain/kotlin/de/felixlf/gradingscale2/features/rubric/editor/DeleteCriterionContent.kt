package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_confirm
import de.felixlf.gradingscale2.features.rubric.components.ConfirmContent
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless body shared by the phone sheet (screen 45: "Cancel" first and filled, then "Delete and recalculate"
 * outlined in error colours, both full width) and the desktop dialog (screen 49: destructive text button at the
 * start, "Cancel" filled at the end). The layout itself is ConfirmContent, shared with the evaluation confirmations.
 */
@Composable
internal fun DeleteCriterionContent(
    title: String,
    body: String,
    layout: CriteriaTreeLayout,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmContent(
        title = title,
        body = body,
        confirmLabel = stringResource(Res.string.rubric_editor_delete_confirm),
        layout = layout,
        onConfirm = onConfirm,
        onCancel = onCancel,
        modifier = modifier,
    )
}

@Composable
private fun DeleteCriterionContentPreview(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    isMain: Boolean,
) = AppTheme(darkTheme = darkTheme) {
    val target = if (isMain) EditRubricPreviewData.grammarTarget else EditRubricPreviewData.accentsTarget
    val impact = if (isMain) EditRubricPreviewData.grammarImpact else EditRubricPreviewData.accentsImpact
    val colorScheme = MaterialTheme.colorScheme
    val color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow
    Surface(color = color) {
        DeleteCriterionContent(
            title = deleteCriterionTitle(target),
            body = deleteCriterionBody(target, impact),
            layout = layout,
            onCancel = {},
            onConfirm = {},
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun DeleteCriterionContentPhoneMainLightPreview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, isMain = true)

@Preview(widthDp = 390)
@Composable
private fun DeleteCriterionContentPhoneLeafDarkPreview() =
    DeleteCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, isMain = false)

@Preview(widthDp = 440)
@Composable
private fun DeleteCriterionContentDesktopMainLightPreview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, isMain = true)

@Preview(widthDp = 440)
@Composable
private fun DeleteCriterionContentDesktopLeafDarkPreview() =
    DeleteCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, isMain = false)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun DeleteCriterionContentPhoneFontScale13Preview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, isMain = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DeleteCriterionContentPhoneFontScale2Preview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, isMain = false)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun DeleteCriterionContentDesktopFontScale13Preview() =
    DeleteCriterionContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop, isMain = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DeleteCriterionContentDesktopFontScale2Preview() =
    DeleteCriterionContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, isMain = false)
