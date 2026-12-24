package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.evaluations.evaluationSubtitle
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

/** What the compact title leaves out, scrolling with the students: the whole name, then class, rubric and progress. */
@Composable
internal fun EvaluationContextItem(uiState: EvaluationUIState, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Text(
            text = nameOrMissing(uiState.name),
            style = MaterialTheme.typography.titleMedium,
            color = if (uiState.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = evaluationSubtitle(uiState),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun evaluationSubtitle(uiState: EvaluationUIState): String =
    evaluationSubtitle(uiState.className, uiState.rubricName, uiState.students.size, uiState.doneCount)

@Composable
private fun EvaluationContextItemPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            listOf("Presentation of the reading project, second term", "").forEach { name ->
                EvaluationContextItem(EvaluationPreviewData.evaluation(name = name))
            }
        }
    }
}

@Preview(widthDp = 304, fontScale = 2f)
@Composable
private fun EvaluationContextItemHugeFontPreview() = EvaluationContextItemPreview(darkTheme = false)

@Preview(widthDp = 616)
@Composable
private fun EvaluationContextItemLowWindowDarkPreview() = EvaluationContextItemPreview(darkTheme = true)
