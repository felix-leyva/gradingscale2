package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_cell_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadge
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private const val GRADE_ROW_CONTENT_TYPE = "levels-grade-row"
private val GRADE_BADGE_SIZE = 32.dp

/** One lazy item per grade (up to 51 for IHK); each row draws its own slice of the list card. */
internal fun LazyListScope.gradeLevelItems(rows: ImmutableList<GradeLevelRow>) {
    itemsIndexed(items = rows, key = { _, row -> "grade-${row.key}" }, contentType = { _, _ -> GRADE_ROW_CONTENT_TYPE }) { index, row ->
        GradeLevelListRow(row = row, isFirst = index == 0, isLast = index == rows.lastIndex)
    }
}

/** Read-only grade row: badge, full name (wraps, never ellipsised) and range; read as "<name>, 92–100%". */
@Composable
internal fun GradeLevelListRow(
    row: GradeLevelRow,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val range = levelRangeText(row.startPercent, row.endPercent)
    val description = stringResource(Res.string.rubric_descriptors_cell_cd, row.name, range)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .levelsCardSegment(isFirst, isLast, MaterialTheme.rubricColors.raisedCard, colorScheme.outlineVariant)
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, top = 6.dp, end = 16.dp, bottom = 6.dp)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LevelBadge(
            text = row.badge,
            style = LevelBadgeStyle.Grade,
            size = fontScaledSize(GRADE_BADGE_SIZE),
            fontSize = levelsBadgeFontSize(LevelBadgeStyle.Grade, row.badge),
        )
        Text(text = row.name, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(text = range, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GradeLevelListPreview(darkTheme: Boolean, rows: ImmutableList<GradeLevelRow>) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(16.dp)) {
            rows.forEachIndexed { index, row -> GradeLevelListRow(row = row, isFirst = index == 0, isLast = index == rows.lastIndex) }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradeLevelListGrundschuleLightPreview() = GradeLevelListPreview(
    darkTheme = false,
    rows = LevelsPreviewData.grundschuleGrade.gradeRows,
)

@Preview(widthDp = 390)
@Composable
private fun GradeLevelListSepDarkPreview() = GradeLevelListPreview(darkTheme = true, rows = LevelsPreviewData.sepGrade.gradeRows)
