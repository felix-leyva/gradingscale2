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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf

/**
 * Phone footer: one full-width 48 dp filled pill with [GradingButtonText] (EditRubricFooter look), disabled without
 * students or while Delete runs. Disabled uses surfaceContainerHighest like the editor footer, so it reads as unavailable.
 * In a low window it gives its margins to the students.
 */
@Composable
internal fun EvaluationFooter(
    uiState: EvaluationUIState,
    onStartGrading: () -> Unit,
    modifier: Modifier = Modifier,
    form: PhoneForm = PhoneForm.Normal,
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onStartGrading,
            enabled = uiState.canStartGrading,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (form == PhoneForm.CompactLow) 4.dp else 12.dp)
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            GradingButtonText(uiState, maxLines = if (form == PhoneForm.CompactLow) 1 else 2)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationFooterLightPreview() = AppTheme(darkTheme = false) {
    EvaluationFooter(uiState = EvaluationPreviewData.evaluation(), onStartGrading = {})
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationFooterUnavailableDarkPreview() = AppTheme(darkTheme = true) {
    EvaluationFooter(uiState = EvaluationPreviewData.evaluation(students = persistentListOf()), onStartGrading = {})
}
