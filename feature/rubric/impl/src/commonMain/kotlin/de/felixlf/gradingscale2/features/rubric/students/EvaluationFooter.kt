package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_start_grading
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Phone footer: one full-width 48 dp filled pill "Start grading" (EditRubricFooter look), disabled without students
 * or while Delete runs. Disabled uses surfaceContainerHighest like the editor footer, so it reads as unavailable.
 */
@Composable
internal fun EvaluationFooter(
    canStartGrading: Boolean,
    onStartGrading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onStartGrading,
            enabled = canStartGrading,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Text(text = stringResource(Res.string.rubric_students_start_grading), textAlign = TextAlign.Center)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationFooterLightPreview() = AppTheme(darkTheme = false) {
    EvaluationFooter(canStartGrading = true, onStartGrading = {})
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationFooterUnavailableDarkPreview() = AppTheme(darkTheme = true) {
    EvaluationFooter(canStartGrading = false, onStartGrading = {})
}
