package de.felixlf.gradingscale2.features.rubric.list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListItem
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/** Card row; a blank name reads "Name missing" in the error colour (drafts may be unnamed). */
@Composable
internal fun RubricListRow(
    item: RubricListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.rubricColors.raisedCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = item.name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) },
                style = MaterialTheme.typography.bodyLarge,
                color = if (item.name.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            item.subject?.let { subject ->
                Text(text = subject, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun RubricListRowLightPreview() = AppTheme(darkTheme = false) {
    RubricListRow(item = RubricListItem(id = "r1", name = "Oral exam, year 9", subject = "Spanish"), onClick = {
    }, modifier = Modifier.padding(16.dp))
}

@Preview(widthDp = 390)
@Composable
private fun RubricListRowNameMissingDarkPreview() = AppTheme(darkTheme = true) {
    RubricListRow(item = RubricListItem(id = "d1", name = "", subject = null), onClick = {}, modifier = Modifier.padding(16.dp))
}
