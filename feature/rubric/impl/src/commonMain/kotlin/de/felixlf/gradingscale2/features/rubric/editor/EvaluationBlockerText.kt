package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.rubric.editor.EvaluationBlocker
import de.felixlf.gradingscale2.theme.AppTheme

/** Why "Use for an evaluation" is off, next to the button in the phone footer and in the desktop header. */
@Composable
internal fun EvaluationBlockerText(blocker: EvaluationBlocker, modifier: Modifier = Modifier) {
    Text(
        text = evaluationBlockerText(blocker),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun EvaluationBlockerTextPreview(darkTheme: Boolean, blocker: EvaluationBlocker) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        EvaluationBlockerText(blocker = blocker)
    }
}

@Preview(widthDp = 358)
@Composable
private fun EvaluationBlockerTextLevelsLightPreview() =
    EvaluationBlockerTextPreview(darkTheme = false, blocker = EvaluationBlocker.NoValidLevels)

@Preview(widthDp = 358, fontScale = 2f)
@Composable
private fun EvaluationBlockerTextScaleLargeFontDarkPreview() =
    EvaluationBlockerTextPreview(darkTheme = true, blocker = EvaluationBlocker.NoGradeScale)
