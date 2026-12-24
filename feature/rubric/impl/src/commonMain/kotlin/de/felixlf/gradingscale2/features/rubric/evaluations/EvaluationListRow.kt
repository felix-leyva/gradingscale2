package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationGroup
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

/**
 * Board F1: the card opens the evaluation, its button goes straight to the next student. From 150 % text the button is
 * below the name, because beside it a long name would have only a few letters per line.
 */
@Composable
internal fun EvaluationListRow(
    item: EvaluationListItem,
    onOpen: () -> Unit,
    onStartGrading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.rubricColors.raisedCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (isLargeFontScale()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                NameAndProgress(item)
                EvaluationGradingButton(item, onStartGrading, Modifier.align(Alignment.End))
            }
        } else {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NameAndProgress(item, Modifier.weight(1f))
                EvaluationGradingButton(item, onStartGrading)
            }
        }
    }
}

@Composable
private fun NameAndProgress(item: EvaluationListItem, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = nameOrMissing(item.name),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = if (item.isNameMissing) colorScheme.error else colorScheme.onSurface,
        )
        Text(
            // "0 of 7 students done" would only repeat the title of the group.
            text = evaluationSubtitle(
                className = item.className,
                rubricName = item.rubricName,
                studentCount = item.studentCount,
                doneCount = item.doneCount.takeIf { item.group != EvaluationGroup.NotStarted },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EvaluationListRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EvaluationPreviewData.listSections.flatMap { it.items }.forEach { item ->
                EvaluationListRow(item = item, onOpen = {}, onStartGrading = {})
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationListRowLightPreview() = EvaluationListRowsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun EvaluationListRowDarkPreview() = EvaluationListRowsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationListRowLargeFontPreview() = EvaluationListRowsPreview(darkTheme = false)
