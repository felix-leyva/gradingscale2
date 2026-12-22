package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.evaluations.leftClassText
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme

/** "No longer in 9b" over the students who left the class, in the look of RosterHeaderRow; a heading for screen readers. */
@Composable
internal fun RosterSectionHeader(className: String, modifier: Modifier = Modifier) {
    Text(
        text = leftClassText(className),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun RosterSectionHeaderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            listOf("9b", "", EvaluationPreviewData.LONG_CLASS_NAME).forEach { RosterSectionHeader(className = it) }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun RosterSectionHeaderLightPreview() = RosterSectionHeaderPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun RosterSectionHeaderDarkPreview() = RosterSectionHeaderPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun RosterSectionHeaderHugeFontPreview() = RosterSectionHeaderPreview(darkTheme = false)
