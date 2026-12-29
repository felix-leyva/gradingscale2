package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluation_done
import de.felixlf.gradingscale2.core.ui.resources.classes_meta_pair
import de.felixlf.gradingscale2.core.ui.resources.classes_rubric_missing
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportItem
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** One evaluation; the whole row is the checkbox. */
@Composable
internal fun ClassExportRow(item: ClassExportItem, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(value = item.isSelected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.isSelected, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = nameOrMissing(item.name), style = MaterialTheme.typography.bodyLarge)
            Text(text = metaText(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun metaText(item: ClassExportItem): String {
    val rubric = item.rubricName?.let { nameOrMissing(it) } ?: stringResource(Res.string.classes_rubric_missing)
    val done = item.doneCount?.let { stringResource(Res.string.classes_evaluation_done, it, item.studentCount) } ?: return rubric
    return stringResource(Res.string.classes_meta_pair, rubric, done)
}

@Composable
private fun ClassExportRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        Column { GradeExportPreviewData.chooseEvaluations.evaluations.takeLast(3).forEach { ClassExportRow(item = it, onToggle = {}) } }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ClassExportRowLightPreview() = ClassExportRowPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ClassExportRowHugeFontDarkPreview() = ClassExportRowPreview(darkTheme = true)
