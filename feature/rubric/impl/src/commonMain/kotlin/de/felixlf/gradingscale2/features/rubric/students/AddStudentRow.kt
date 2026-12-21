package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_add
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_add_placeholder
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val FIELD_MIN_WIDTH = 180.dp

/**
 * Outlined "Student name" field + Add. Enter adds too; the field then clears and keeps focus for the next name (the
 * keyboard action is handled without the default "done", which would drop focus). Blank text adds nothing (OQ-12).
 * A FlowRow: at 320 dp × 200 % "Add" wraps right-aligned under the field instead of squeezing it (spec §11).
 */
@Composable
internal fun AddStudentRow(
    onAdd: (text: String) -> Unit,
    modifier: Modifier = Modifier,
    initialText: String = "",
) {
    val state = rememberTextFieldState(initialText)
    val add = {
        val text = state.text.toString()
        if (text.isNotBlank()) {
            onAdd(text)
            state.clearText()
        }
    }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            state = state,
            modifier = Modifier.weight(1f).widthIn(min = FIELD_MIN_WIDTH),
            lineLimits = TextFieldLineLimits.SingleLine,
            placeholder = {
                Text(
                    stringResource(Res.string.rubric_students_add_placeholder),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            onKeyboardAction = { add() },
            textStyle = MaterialTheme.typography.bodyLarge,
        )
        FilledTonalButton(onClick = add, enabled = state.text.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.rubric_students_add))
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun AddStudentRowEmptyLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) { AddStudentRow(onAdd = {}, modifier = Modifier.padding(16.dp)) }
}

@Preview(widthDp = 390)
@Composable
private fun AddStudentRowTypedDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        AddStudentRow(onAdd = {}, initialText = "Emre Yilmaz", modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AddStudentRowLargeFontPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) { AddStudentRow(onAdd = {}, modifier = Modifier.padding(16.dp)) }
}
