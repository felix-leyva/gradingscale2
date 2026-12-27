package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_criteria_header
import de.felixlf.gradingscale2.entities.features.shared.SharedCriterionRow
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Main criteria with their weights, sub-criteria indented below them with their share of the main one. */
@Composable
internal fun SharedCriteriaTable(rows: ImmutableList<SharedCriterionRow>, modifier: Modifier = Modifier) {
    SharedTable(title = stringResource(Res.string.shared_criteria_header), modifier = modifier) {
        rows.forEach { row -> CriterionRow(row) }
    }
}

@Composable
private fun CriterionRow(row: SharedCriterionRow) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    SharedTableRow(
        label = row.name,
        value = "${row.weight.fractionToPercentText()}%",
        isMain = !row.isSub,
        indent = if (row.isSub) 16 else 0,
    )
}

@Composable
internal fun SharedTable(title: String, modifier: Modifier = Modifier, rows: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Text(
                text = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(16.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            rows()
        }
    }
}

/** Name and number are read together by a screen reader. */
@Composable
internal fun SharedTableRow(label: String, value: String, isMain: Boolean, indent: Int = 0) {
    val background = if (isMain) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface
    val weight = if (isMain) FontWeight.SemiBold else FontWeight.Normal
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .semantics(mergeDescendants = true) {}
            .padding(start = (16 + indent).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharedCriteriaTablePreview() = AppTheme(darkTheme = false) {
    SharedCriteriaTable(SharedPreviewData.rubric.criteria)
}
