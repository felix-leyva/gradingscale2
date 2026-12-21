package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_add_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_rename_title
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.ModalFormLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextFieldContent
import org.jetbrains.compose.resources.stringResource

/** "Rename student": one field and Save. A blank name is allowed and only marked "Name missing" in the list (OQ-12). */
@Composable
internal fun StudentNameContent(
    initialName: String,
    layout: CriteriaTreeLayout,
    onSave: (name: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTextFieldState(initialName)
    ModalFormLayout(
        title = stringResource(Res.string.rubric_students_rename_title),
        layout = layout,
        primaryLabel = stringResource(Res.string.rubric_evaluation_save),
        onPrimary = { onSave(state.text.toString()) },
        onCancel = onCancel,
        modifier = modifier,
    ) {
        LabeledTextFieldContent(
            state = state,
            label = stringResource(Res.string.rubric_evaluation_name_label),
            placeholder = stringResource(Res.string.rubric_students_add_placeholder),
        )
    }
}

@Composable
private fun StudentNameContentPreview(darkTheme: Boolean, layout: CriteriaTreeLayout) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        StudentNameContent(initialName = "Anna Becker", layout = layout, onSave = {}, onCancel = {})
    }
}

@Preview(widthDp = 320)
@Composable
private fun StudentNameContentPhoneLightPreview() = StudentNameContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone)

@Preview(widthDp = 440)
@Composable
private fun StudentNameContentDesktopDarkPreview() = StudentNameContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Desktop)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentNameContentLargeFontPreview() = StudentNameContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone)
