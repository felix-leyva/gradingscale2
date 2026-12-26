package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.classes.students.StudentEvaluationItem
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

/**
 * One evaluation of the student (boards 59/65): name, "9b · Oral exam, year 9", then status and grade. A FlowRow, so
 * at 200 % the status and grade drop under the name instead of squeezing it (canvas flex-wrap). Not tappable: the
 * boards draw no chevron here.
 */
@Composable
internal fun StudentEvaluationRow(item: StudentEvaluationItem, layout: AdaptiveLayout, modifier: Modifier = Modifier) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isDesktop) 56.dp else 60.dp)
            .background(MaterialTheme.rubricColors.raisedCard, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = if (isDesktop) 6.dp else 8.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        // Centred lines: a one-line row stays in the middle of its 56/60 dp minimum height.
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.widthIn(min = 150.dp).weight(1f)) {
            Text(
                text = nameOrMissing(item.name),
                style = if (isDesktop) {
                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                } else {
                    MaterialTheme.typography.bodyLarge
                },
            )
            Text(
                text = studentEvaluationMetaText(item),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ResultCell(item = item, isDesktop = isDesktop)
    }
}

/** "84%" beside the serif grade; the grade column keeps its width so rows without a grade line up (canvas min-width). */
@Composable
private fun ResultCell(item: StudentEvaluationItem, isDesktop: Boolean) {
    val status = studentEvaluationStatusText(item) ?: return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = if (item.isUnreadable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = item.gradeName.orEmpty(),
            style = TextStyle(
                fontFamily = FontFamily.Serif,
                fontSize = if (isDesktop) 22.sp else 24.sp,
                lineHeight = if (isDesktop) 28.sp else 32.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 20.dp),
        )
    }
}

@Composable
private fun StudentEvaluationRowPreview(darkTheme: Boolean, layout: AdaptiveLayout) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val items = StudentsPreviewData.lena.evaluations + StudentsPreviewData.noClassConfirm.evaluations
            (items + StudentsPreviewData.unreadableEvaluations).forEach {
                StudentEvaluationRow(item = it, layout = layout)
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun StudentEvaluationRowLightPreview() = StudentEvaluationRowPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 440)
@Composable
private fun StudentEvaluationRowDesktopDarkPreview() = StudentEvaluationRowPreview(darkTheme = true, layout = AdaptiveLayout.Desktop)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentEvaluationRowHugeFontPreview() = StudentEvaluationRowPreview(darkTheme = false, layout = AdaptiveLayout.Phone)
