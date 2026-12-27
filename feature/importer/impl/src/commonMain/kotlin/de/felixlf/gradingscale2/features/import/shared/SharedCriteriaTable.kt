package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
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

@Preview(widthDp = 390)
@Composable
private fun SharedCriteriaTablePreview() = AppTheme(darkTheme = false) {
    SharedCriteriaTable(SharedPreviewData.rubric.criteria)
}
