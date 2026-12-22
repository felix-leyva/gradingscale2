package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_edit_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_students_of
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_students_of_unnamed
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * "Students of 9b" over an evaluation's students, with the way to change them: "Edit class" opens the class. A class
 * without a name reads "Students of this class". A FlowRow, so with large text the button wraps below the name.
 */
@Composable
internal fun RosterHeaderRow(className: String, onEditClass: () -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (className.isBlank()) {
                stringResource(Res.string.rubric_evaluation_students_of_unnamed)
            } else {
                stringResource(Res.string.rubric_evaluation_students_of, className)
            },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TextButton(onClick = onEditClass, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.rubric_evaluation_edit_class))
        }
    }
}

@Composable
private fun RosterHeaderRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            listOf("9b", "", EvaluationPreviewData.LONG_CLASS_NAME).forEach { className ->
                RosterHeaderRow(className = className, onEditClass = {})
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun RosterHeaderRowLightPreview() = RosterHeaderRowPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun RosterHeaderRowDarkPreview() = RosterHeaderRowPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun RosterHeaderRowHugeFontPreview() = RosterHeaderRowPreview(darkTheme = false)
