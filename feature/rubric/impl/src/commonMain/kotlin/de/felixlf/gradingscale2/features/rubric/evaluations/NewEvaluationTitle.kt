package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_new_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_subtitle
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** "New evaluation" in the boards' phone and desktop sizes + the rubric it uses; null = the form has a field for it. */
@Composable
internal fun NewEvaluationTitle(rubricName: String?, fontSize: TextUnit, lineHeight: TextUnit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(Res.string.rubric_evaluation_new_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.Normal,
            ),
            modifier = Modifier.semantics { heading() },
        )
        if (rubricName != null) {
            Text(
                text = stringResource(Res.string.rubric_evaluations_subtitle, nameOrMissing(rubricName)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NewEvaluationTitlePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        NewEvaluationTitle(NewEvaluationPreviewData.RUBRIC_NAME, fontSize = 22.sp, lineHeight = 28.sp, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 320)
@Composable
private fun NewEvaluationTitleLightPreview() = NewEvaluationTitlePreview(darkTheme = false)

@Preview(widthDp = 320)
@Composable
private fun NewEvaluationTitleDarkPreview() = NewEvaluationTitlePreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun NewEvaluationTitleHugeFontPreview() = NewEvaluationTitlePreview(darkTheme = false)
