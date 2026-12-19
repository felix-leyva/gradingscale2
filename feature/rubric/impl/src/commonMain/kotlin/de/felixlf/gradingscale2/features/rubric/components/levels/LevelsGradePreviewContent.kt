package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_row_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private val PANEL_SHAPE = RoundedCornerShape(16.dp)
private const val GRADE_MAX_LINES = 2

/** "Preview · where each grade lands" panel (screen 26): one row per grade with the level(s) it falls into. */
@Composable
internal fun LevelsGradePreviewContent(
    scaleName: String,
    rows: ImmutableList<GradePreviewRow>,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rangeTexts = rows.map { levelRangeText(it.startPercent, it.endPercent) }
    val rangeWidth = rememberRangeColumnWidth(rangeTexts, stringResource(Res.string.rubric_levels_preview_range), captionStyle())
    Column(
        modifier = modifier
            .clip(PANEL_SHAPE)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(1.dp, colorScheme.outlineVariant, PANEL_SHAPE)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = stringResource(Res.string.rubric_levels_preview_title), style = captionStyle(), color = colorScheme.onSurfaceVariant)
        Text(text = scaleName, style = MaterialTheme.typography.bodyLarge, color = colorScheme.onSurface)
        ColumnHeaders(rangeWidth)
        rows.forEachIndexed { index, row -> PreviewRow(row = row, range = rangeTexts[index], rangeWidth = rangeWidth) }
    }
}

@Composable
private fun captionStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Medium)

@Composable
private fun ColumnHeaders(rangeWidth: Dp) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    GradePreviewRowLayout(
        rangeWidth = rangeWidth,
        grade = { Text(stringResource(Res.string.rubric_levels_preview_grade), style = captionStyle(), color = color) },
        range = { Text(stringResource(Res.string.rubric_levels_preview_range), style = captionStyle(), color = color, softWrap = false) },
        level = { Text(stringResource(Res.string.rubric_levels_preview_level), style = captionStyle(), color = color) },
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
    )
}

/** The grade name wraps at word boundaries and is capped at two lines; the full name stays in the merged a11y text. */
@Composable
private fun PreviewRow(row: GradePreviewRow, range: String, rangeWidth: Dp) {
    val colorScheme = MaterialTheme.colorScheme
    val levelText = gradePreviewLevelText(row)
    val bodyStyle = MaterialTheme.typography.bodyMedium
    val description = stringResource(Res.string.rubric_levels_preview_row_cd, row.gradeName, range, levelText)
    Column(modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
        GradePreviewRowLayout(
            rangeWidth = rangeWidth,
            grade = {
                Text(
                    text = row.gradeName,
                    style = bodyStyle,
                    color = colorScheme.onSurface,
                    maxLines = GRADE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            range = { Text(text = range, style = bodyStyle, color = colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false) },
            level = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(swatchColor(row)))
                    Text(text = levelText, style = bodyStyle, color = levelTextColor(row))
                }
            },
            modifier = Modifier.heightIn(min = 32.dp).padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun swatchColor(row: GradePreviewRow): Color = when {
    row.isOwnLevel -> MaterialTheme.colorScheme.primaryContainer
    row.firstRampIndex == null -> MaterialTheme.colorScheme.surfaceContainerHighest
    else -> MaterialTheme.rubricColors.levelRampColor(row.firstRampIndex).container
}

@Composable
private fun levelTextColor(row: GradePreviewRow): Color =
    if (row.isSplit || row.isUncovered) MaterialTheme.rubricColors.warning else MaterialTheme.colorScheme.onSurface

@Composable
private fun LevelsGradePreviewContentPreview(darkTheme: Boolean, model: LevelsStepModel) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        LevelsGradePreviewContent(scaleName = model.scaleName, rows = model.gradePreview, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 490)
@Composable
private fun LevelsGradePreviewKmkLightPreview() = LevelsGradePreviewContentPreview(darkTheme = false, model = LevelsPreviewData.kmkPreset)

@Preview(widthDp = 490)
@Composable
private fun LevelsGradePreviewInvalidDarkPreview() = LevelsGradePreviewContentPreview(
    darkTheme = true,
    model = LevelsPreviewData.grundschuleInvalid,
)

@Preview(widthDp = 490)
@Composable
private fun LevelsGradePreviewSepLightPreview() = LevelsGradePreviewContentPreview(darkTheme = false, model = LevelsPreviewData.sepPreset)
