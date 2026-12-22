package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.features.rubric.evaluations.studentStatusText
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * One student in the row look of boards 03 / 06: min 56 dp pill, name (16/24), status (12/16, onSurfaceVariant) and,
 * only when complete, the grade on the right (serif 24/32). The evaluation's student list and the grading pickers show it.
 * A blank name reads "Name missing" in the error colour (OQ-12). [isCurrent] marks the student being graded with the
 * amber "current" container (board tertiary-container #ffebcd = rubricColors.warningContainer; the theme's tertiary
 * is blue, #18 deviation 7); the evaluation list keeps false.
 */
@Composable
internal fun StudentStatusRow(
    item: StudentStatusItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
) {
    val rubricColors = MaterialTheme.rubricColors
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).semantics { if (isCurrent) selected = true },
        shape = RoundedCornerShape(28.dp),
        color = if (isCurrent) rubricColors.warningContainer else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) },
                    style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontSize = 16.sp, lineHeight = 24.sp)),
                    color = when {
                        item.isNameMissing -> MaterialTheme.colorScheme.error
                        isCurrent -> rubricColors.onWarningContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                studentStatusText(item)?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item.gradeName?.let { grade ->
                Text(
                    text = grade,
                    style = MaterialTheme.typography.headlineSmall.merge(
                        TextStyle(fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 32.sp),
                    ),
                    color = if (isCurrent) rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun StudentStatusRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            EvaluationPreviewData.previewRows.forEachIndexed { index, item ->
                StudentStatusRow(item = item, onClick = {}, modifier = Modifier.fillMaxWidth(), isCurrent = index == 2)
            }
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun StudentStatusRowLightPreview() = StudentStatusRowsPreview(darkTheme = false)

@Preview(widthDp = 320)
@Composable
private fun StudentStatusRowDarkPreview() = StudentStatusRowsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentStatusRowLargeFontPreview() = StudentStatusRowsPreview(darkTheme = false)
