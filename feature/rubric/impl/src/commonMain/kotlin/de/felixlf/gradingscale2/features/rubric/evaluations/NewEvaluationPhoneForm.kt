package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_close_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_start_grading
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import org.jetbrains.compose.resources.stringResource

/**
 * Board 60: the fields scroll between the title and a fixed full-width button, however many classes there are. The two
 * give way to the fields while the keyboard leaves no [room].
 */
@Composable
internal fun NewEvaluationPhoneForm(
    rubricName: String?,
    canStart: Boolean,
    onStartGrading: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable () -> Unit,
    room: KeyboardRoom = currentKeyboardRoom(),
) {
    val isFull = room == KeyboardRoom.Full
    Column(modifier = modifier.fillMaxWidth()) {
        if (room != KeyboardRoom.FieldOnly) TitleRow(rubricName = rubricName.takeIf { isFull }, onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { fields() }
        if (isFull) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Button(
                onClick = onStartGrading,
                enabled = canStart,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp).fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(text = stringResource(Res.string.rubric_students_start_grading), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun TitleRow(rubricName: String?, onClose: () -> Unit) {
    Row(
        // No gap: the button's own inset separates them, and at 320 dp × 200 % the title needs the width.
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NewEvaluationTitle(rubricName, fontSize = 22.sp, lineHeight = 28.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.rubric_grading_close_cd))
        }
    }
}

@Composable
private fun NewEvaluationPhoneFormPreview(
    darkTheme: Boolean,
    canStart: Boolean,
    room: KeyboardRoom = KeyboardRoom.Full,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        NewEvaluationPhoneForm(
            rubricName = NewEvaluationPreviewData.RUBRIC_NAME,
            canStart = canStart,
            onStartGrading = {},
            onClose = {},
            room = room,
            fields = { Text(text = "Fields", style = MaterialTheme.typography.bodyLarge) },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun NewEvaluationPhoneFormLightPreview() = NewEvaluationPhoneFormPreview(darkTheme = false, canStart = true)

@Preview(widthDp = 390)
@Composable
private fun NewEvaluationPhoneFormDarkPreview() = NewEvaluationPhoneFormPreview(darkTheme = true, canStart = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun NewEvaluationPhoneFormHugeFontPreview() = NewEvaluationPhoneFormPreview(darkTheme = false, canStart = true)

@Preview(widthDp = 592)
@Composable
private fun NewEvaluationPhoneFormShortPreview() =
    NewEvaluationPhoneFormPreview(darkTheme = false, canStart = true, room = KeyboardRoom.Short)
