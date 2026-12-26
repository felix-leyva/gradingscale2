package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.features.rubric.components.levels.gradeBadgeText
import de.felixlf.gradingscale2.features.rubric.evaluations.studentStatusText
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

/**
 * One full-width row of the desktop student menu (board lines 34–43): name, status ("87.7%", "3 of 6 graded",
 * "Not started") and the serif grade once complete; the current student sits on the amber warningContainer.
 */
@Composable
internal fun GradingStudentMenuRow(
    item: StudentStatusItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = if (isCurrent) MaterialTheme.rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (isCurrent) MaterialTheme.rubricColors.warningContainer else Color.Transparent)
            .selectable(selected = isCurrent, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nameOrMissing(item.name),
                style = desktopTextStyle(16, 24),
                color = if (item.isNameMissing) MaterialTheme.colorScheme.error else content,
            )
            studentStatusText(item)?.let {
                Text(
                    text = it,
                    style = desktopTextStyle(12, 16),
                    color = when {
                        item.isUnreadable -> MaterialTheme.colorScheme.error
                        isCurrent -> content
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        item.gradeName?.let {
            Text(
                text = gradeBadgeText(it),
                style = desktopSerifStyle(22, 28),
                color = content,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun GradingStudentMenuRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val rows = EvaluationPreviewData.previewRows
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.width(300.dp)) {
            GradingStudentMenuRow(item = rows[0], isCurrent = true, onClick = {})
            GradingStudentMenuRow(item = rows[2], isCurrent = false, onClick = {})
            GradingStudentMenuRow(item = rows[3], isCurrent = false, onClick = {})
            GradingStudentMenuRow(item = rows[4], isCurrent = false, onClick = {})
            EvaluationPreviewData.unreadableRows.forEachIndexed { index, item ->
                GradingStudentMenuRow(item = item, isCurrent = index == 0, onClick = {})
            }
        }
    }
}

@Preview
@Composable
private fun GradingStudentMenuRowLightPreview() = GradingStudentMenuRowsPreview(darkTheme = false)

@Preview
@Composable
private fun GradingStudentMenuRowDarkPreview() = GradingStudentMenuRowsPreview(darkTheme = true)
