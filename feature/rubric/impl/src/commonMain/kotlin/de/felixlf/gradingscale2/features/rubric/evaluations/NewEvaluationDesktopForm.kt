package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_cancel
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_start_grading
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Board 66: the whole dialog scrolls when the window is too short for it. */
@Composable
internal fun NewEvaluationDesktopForm(
    rubricName: String?,
    canStart: Boolean,
    onStartGrading: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        NewEvaluationTitle(rubricName, fontSize = 24.sp, lineHeight = 32.sp)
        fields()
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(Res.string.rubric_editor_delete_cancel))
            }
            Button(
                onClick = onStartGrading,
                enabled = canStart,
                modifier = Modifier.heightIn(min = 40.dp),
            ) { Text(stringResource(Res.string.rubric_students_start_grading)) }
        }
    }
}

@Composable
private fun NewEvaluationDesktopFormPreview(darkTheme: Boolean, canStart: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        NewEvaluationDesktopForm(
            rubricName = NewEvaluationPreviewData.RUBRIC_NAME,
            canStart = canStart,
            onStartGrading = {},
            onClose = {},
            fields = { Text(text = "Fields", style = MaterialTheme.typography.bodyLarge) },
        )
    }
}

@Preview(widthDp = 560)
@Composable
private fun NewEvaluationDesktopFormLightPreview() = NewEvaluationDesktopFormPreview(darkTheme = false, canStart = true)

@Preview(widthDp = 560)
@Composable
private fun NewEvaluationDesktopFormDarkPreview() = NewEvaluationDesktopFormPreview(darkTheme = true, canStart = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun NewEvaluationDesktopFormHugeFontPreview() = NewEvaluationDesktopFormPreview(darkTheme = false, canStart = true)
