package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_cell_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_cell_entered
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_cell_fallback
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_cell_note_cd
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridCell
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

private val CELL_SHAPE = RoundedCornerShape(8.dp)

/**
 * One descriptor cell (board: padding 6 around a 72 dp button, 2 dp border, 13/18). Selected = primaryContainer with a
 * primary border and Medium text; colours switch instantly (no animate*AsState, desktop resize rule). A blank
 * descriptor shows the level name in italics, with "from the grade scale" for grade levels; the selected cell of an
 * exact value adds "entered 88%" (OQ-3). The screen reader label replaces the texts, so it repeats that note. Clicking
 * the selected cell sends nothing.
 */
@Composable
internal fun GradingGridCellButton(
    cell: GradingGridCell,
    criterionName: String,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val note = cellNote(cell)
    val contentDescription = if (note == null) {
        stringResource(Res.string.rubric_grading_desktop_cell_cd, criterionName, cell.text)
    } else {
        stringResource(Res.string.rubric_grading_desktop_cell_note_cd, criterionName, cell.text, note)
    }
    Box(modifier = modifier.padding(6.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .heightIn(min = 72.dp)
                .clip(CELL_SHAPE)
                .background(if (cell.isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.rubricColors.raisedCard)
                .border(2.dp, if (cell.isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, CELL_SHAPE)
                .selectable(selected = cell.isSelected, role = Role.RadioButton) { cell.chooseCommand?.let(onCommand) }
                .semantics { this.contentDescription = contentDescription }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = cell.text, style = cellTextStyle(cell), color = cellTextColor(cell.isSelected))
            note?.let { CellNote(text = it, isSelected = cell.isSelected) }
        }
    }
}

@Composable
private fun cellNote(cell: GradingGridCell): String? {
    val entered = cell.enteredPercentText
    return when {
        entered != null -> stringResource(Res.string.rubric_grading_desktop_cell_entered, entered.localizedDecimals())
        cell.isFallback && cell.isGradeLevel -> stringResource(Res.string.rubric_grading_desktop_cell_fallback)
        else -> null
    }
}

@Composable
private fun CellNote(text: String, isSelected: Boolean) {
    Text(
        text = text,
        style = desktopTextStyle(11, 14),
        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun cellTextStyle(cell: GradingGridCell): TextStyle = desktopTextStyle(
    size = 13,
    lineHeight = 18,
    weight = if (cell.isSelected) FontWeight.Medium else FontWeight.Normal,
).merge(TextStyle(fontStyle = if (cell.isFallback) FontStyle.Italic else FontStyle.Normal))

@Composable
private fun cellTextColor(isSelected: Boolean): Color =
    if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun GradingGridCellButtonsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val german = GradingDesktopPreviewData.germanGrid
    val lena = GradingDesktopPreviewData.lenaGrid
    val custom = GradingDesktopPreviewData.customGrid
    val cells = listOf(
        GradingDesktopPreviewData.cellOf(german, "range", "de-2"),
        GradingDesktopPreviewData.cellOf(german, "range", "de-1"),
        GradingDesktopPreviewData.cellOf(german, "structure", "de-5"),
        GradingDesktopPreviewData.cellOf(custom, "range", "L3"),
        GradingDesktopPreviewData.cellOf(lena, "accents", "de-2"),
        GradingDesktopPreviewData.cellOf(german, "conj", "de-3"),
    )
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row {
            cells.forEach { cell ->
                GradingGridCellButton(cell = cell, criterionName = cell.criterionId, onCommand = {}, modifier = Modifier.width(148.dp))
            }
        }
    }
}

@Preview(widthDp = 900)
@Composable
private fun GradingGridCellButtonLightPreview() = GradingGridCellButtonsPreview(darkTheme = false)

@Preview(widthDp = 900)
@Composable
private fun GradingGridCellButtonDarkPreview() = GradingGridCellButtonsPreview(darkTheme = true)
