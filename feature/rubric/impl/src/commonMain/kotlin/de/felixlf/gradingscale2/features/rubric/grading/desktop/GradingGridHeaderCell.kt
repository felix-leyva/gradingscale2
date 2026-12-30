package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_clear
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_clear_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_top_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_level_gone
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_quick_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_unreadable
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridHeader
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridRow
import de.felixlf.gradingscale2.entities.features.rubric.grading.quickPercentCommand
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.QuickPercentButtons
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

private val COLUMN_PADDING = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
private val ROW_PADDING = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

/**
 * A level or leaf header, as a column header (top-aligned, padding 10/12) or as the sticky row header (centred,
 * padding 12/16). Levels: the number, the full name when it says more, and the range (OQ-4, both orientations).
 * Leaves: name, "60% of Vocabulary" in rows or "Vocabulary" / "Top level" as a column, the share, "Can't be read.
 * Choose again." for a damaged grade, "This level no longer exists. Choose again." for a gone level,
 * "100%" / "0%" and "× Clear".
 */
@Composable
internal fun GradingGridHeaderCell(
    header: GradingGridHeader,
    isColumn: Boolean,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(if (isColumn) COLUMN_PADDING else ROW_PADDING),
        verticalArrangement = if (isColumn) Arrangement.Top else Arrangement.Center,
    ) {
        when (header) {
            is GradingGridHeader.Level -> LevelLines(header)
            is GradingGridHeader.Leaf -> LeafLines(header, isColumn, onCommand)
        }
    }
}

@Composable
private fun LevelLines(level: GradingGridHeader.Level) {
    Text(text = level.badgeText, style = desktopTextStyle(16, 24, FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
    level.fullName?.let { Text(text = it, style = desktopTextStyle(12, 16), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    MetaLine(levelRangeText(level))
}

@Composable
private fun LeafLines(leaf: GradingGridHeader.Leaf, isColumn: Boolean, onCommand: (GradeStudentCommand) -> Unit) {
    Text(
        text = nameOrMissing(leaf.name),
        style = desktopTextStyle(16, 24, if (isColumn) FontWeight.Medium else FontWeight.Normal),
        color = if (leaf.name.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
    val context = if (isColumn) leaf.parentName ?: stringResource(Res.string.rubric_grading_desktop_top_level) else shareOfParentText(leaf)
    context?.let { MetaLine(it) }
    MetaLine(shareOfFinalText(leaf))
    if (leaf.isDamaged) {
        MetaLine(text = stringResource(Res.string.rubric_grading_unreadable), color = MaterialTheme.colorScheme.error)
    }
    if (leaf.isLevelGone) {
        MetaLine(text = stringResource(Res.string.rubric_grading_level_gone), color = MaterialTheme.colorScheme.error)
    }
    LeafQuickPercentButtons(leaf, onCommand)
    if (leaf.canClear) ClearButton(nameOrMissing(leaf.name)) { onCommand(GradeStudentCommand.ClearGrade(leaf.key)) }
}

/** Here and not in columns of their own: this cell stays in view while the grid scrolls sideways, and the grid stays as wide. */
@Composable
private fun LeafQuickPercentButtons(leaf: GradingGridHeader.Leaf, onCommand: (GradeStudentCommand) -> Unit) {
    val criterionName = nameOrMissing(leaf.name)
    QuickPercentButtons(
        selected = leaf.quickPercent,
        contentDescription = { percentText -> stringResource(Res.string.rubric_grading_quick_cd, criterionName, percentText) },
        onClick = { tapped -> onCommand(quickPercentCommand(leaf.key, leaf.quickPercent, tapped)) },
        modifier = Modifier.padding(top = 4.dp),
        isCompact = true,
    )
}

@Composable
private fun MetaLine(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text = text, style = desktopTextStyle(12, 16), color = color)
}

/** Board "× Clear": 28 dp, 12 sp Medium, pulled 8 dp to the start so the icon lines up with the text above. */
@Composable
private fun ClearButton(criterionName: String, onClick: () -> Unit) {
    val description = stringResource(Res.string.rubric_grading_desktop_clear_cd, criterionName)
    Row(
        modifier = Modifier
            .padding(top = 4.dp)
            .offset(x = (-8).dp)
            .heightIn(min = 28.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(imageVector = Icons.Rounded.Close, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            text = stringResource(Res.string.rubric_grading_desktop_clear),
            style = desktopTextStyle(12, 16, FontWeight.Medium),
            color = color,
        )
    }
}

@Composable
private fun GradingGridHeaderCellsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val german = GradingDesktopPreviewData.germanGrid
    val lena = GradingDesktopPreviewData.lenaGrid
    val leafRows = { grid: GradingGrid ->
        grid.rows.filterIsInstance<GradingGridRow.Cells>().map { it.header }
    }
    val columns = listOf(
        german.columns.first(),
        GradingDesktopPreviewData.kmkGrid.columns.first(),
        GradingDesktopPreviewData.customGrid.columns.first(),
    )
    val rowHeaders = listOf(leafRows(german).first(), leafRows(lena)[3], leafRows(german).last(), leafRows(lena).last())
    val damaged = leafRows(checkNotNull(GradingDesktopPreviewData.damaged.grid))
        .filterIsInstance<GradingGridHeader.Leaf>()
        .filter { it.isDamaged }
    val gone = leafRows(checkNotNull(GradingPreviewData.levelGone.grid))
        .filterIsInstance<GradingGridHeader.Leaf>()
        .filter { it.isLevelGone }
    val full = leafRows(checkNotNull(GradingPreviewData.quickPercent(QuickPercent.Full).grid))
        .filterIsInstance<GradingGridHeader.Leaf>()
        .filter { it.quickPercent != null }
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row { columns.forEach { GradingGridHeaderCell(it, isColumn = true, onCommand = {}, modifier = Modifier.width(148.dp)) } }
            Row { rowHeaders.forEach { GradingGridHeaderCell(it, isColumn = false, onCommand = {}, modifier = Modifier.width(190.dp)) } }
            Row { damaged.forEach { GradingGridHeaderCell(it, isColumn = false, onCommand = {}, modifier = Modifier.width(190.dp)) } }
            Row { damaged.forEach { GradingGridHeaderCell(it, isColumn = true, onCommand = {}, modifier = Modifier.width(148.dp)) } }
            Row { gone.forEach { GradingGridHeaderCell(it, isColumn = false, onCommand = {}, modifier = Modifier.width(190.dp)) } }
            Row { gone.forEach { GradingGridHeaderCell(it, isColumn = true, onCommand = {}, modifier = Modifier.width(148.dp)) } }
            Row {
                full.forEach { GradingGridHeaderCell(it, isColumn = false, onCommand = {}, modifier = Modifier.width(190.dp)) }
                full.forEach { GradingGridHeaderCell(it, isColumn = true, onCommand = {}, modifier = Modifier.width(148.dp)) }
            }
            Row {
                listOf(
                    GradingDesktopPreviewData.swappedGrid.columns.first(),
                    GradingDesktopPreviewData.swappedGrid.columns.last(),
                ).forEach {
                    GradingGridHeaderCell(it, isColumn = true, onCommand = {}, modifier = Modifier.width(190.dp))
                }
            }
        }
    }
}

@Preview(widthDp = 800)
@Composable
private fun GradingGridHeaderCellLightPreview() = GradingGridHeaderCellsPreview(darkTheme = false)

@Preview(widthDp = 800)
@Composable
private fun GradingGridHeaderCellDarkPreview() = GradingGridHeaderCellsPreview(darkTheme = true)

@Preview(widthDp = 800, fontScale = 2f)
@Composable
private fun GradingGridHeaderCellHugeFontPreview() = GradingGridHeaderCellsPreview(darkTheme = false)
