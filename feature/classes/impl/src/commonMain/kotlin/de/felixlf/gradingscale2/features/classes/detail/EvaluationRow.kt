package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassEvaluationItem
import de.felixlf.gradingscale2.features.classes.components.ChevronIcon
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/** One evaluation using the class: raised 12 dp row, name, "Rubric “…” · 4 of 6 done", chevron; opens the evaluation. */
@Composable
internal fun EvaluationRow(item: ClassEvaluationItem, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(shape)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = nameOrMissing(item.name), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = evaluationMetaText(item),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ChevronIcon()
    }
}

@Composable
private fun EvaluationRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ClassesPreviewData.classNineB.evaluations.forEach { EvaluationRow(item = it, onOpen = {}) }
            EvaluationRow(item = ClassEvaluationItem("e3", "Final oral exam", null, null, 6), onOpen = {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun EvaluationRowLightPreview() = EvaluationRowPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun EvaluationRowDarkPreview() = EvaluationRowPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationRowHugeFontPreview() = EvaluationRowPreview(darkTheme = false)
