package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_paste_add
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_paste_hint
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_paste_title
import de.felixlf.gradingscale2.entities.rubric.StudentNameParser
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.ModalFormLayout
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val MIN_LINES = 5

/**
 * "Paste names": a plain multi-line field (LabeledTextFieldContent is single-line), one name per line (OQ-11). The
 * primary button counts what would be added with the same StudentNameParser the UIModel uses ("Add 6 students"),
 * and is disabled at 0.
 */
@Composable
internal fun PasteStudentsContent(
    layout: CriteriaTreeLayout,
    onAdd: (text: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    initialText: String = "",
) {
    val state = rememberTextFieldState(initialText)
    val text = state.text.toString()
    val nameCount = remember(text) { StudentNameParser.parse(text).size }
    ModalFormLayout(
        title = stringResource(Res.string.rubric_students_paste_title),
        layout = layout,
        primaryLabel = pluralStringResource(Res.plurals.rubric_students_paste_add, nameCount, nameCount),
        primaryEnabled = nameCount > 0,
        onPrimary = { onAdd(text) },
        onCancel = onCancel,
        modifier = modifier,
    ) {
        OutlinedTextField(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = MIN_LINES, maxHeightInLines = MIN_LINES * 2),
            placeholder = { Text(stringResource(Res.string.rubric_students_paste_hint), color = MaterialTheme.colorScheme.onSurfaceVariant) },
            textStyle = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun PasteStudentsContentPreview(darkTheme: Boolean, layout: CriteriaTreeLayout, text: String) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == CriteriaTreeLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        PasteStudentsContent(layout = layout, onAdd = {}, onCancel = {}, initialText = text)
    }
}

private const val PASTED_CLASS = "Anna Becker\nJonas Weber\nLena Hoffmann\n\nPaul Schneider\nMia Koch\nEmre Yilmaz"

@Preview(widthDp = 320)
@Composable
private fun PasteStudentsContentEmptyPhonePreview() = PasteStudentsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, text = "")

@Preview(widthDp = 320)
@Composable
private fun PasteStudentsContentFilledPhoneDarkPreview() =
    PasteStudentsContentPreview(darkTheme = true, layout = CriteriaTreeLayout.Phone, text = PASTED_CLASS)

@Preview(widthDp = 440)
@Composable
private fun PasteStudentsContentFilledDesktopPreview() =
    PasteStudentsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Desktop, text = PASTED_CLASS)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PasteStudentsContentLargeFontPreview() =
    PasteStudentsContentPreview(darkTheme = false, layout = CriteriaTreeLayout.Phone, text = PASTED_CLASS)
