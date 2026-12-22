package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.ImmutableList

private val SUB_CRITERION_INDENT = 20.dp
private val GRADED_DIRECTLY_INDENT = 12.dp

/**
 * One leaf row: sticky name cell + one cell per level, all stretched to the tallest cell so borders and the sticky
 * background line up while text areas grow. Reports focus via onFocusChanged { hasFocus } on the whole row so the
 * sticky name cell can be highlighted. [focusLevelKey] is the cell of this row the host wants focused once.
 */
@Composable
internal fun DescriptorTableRow(
    row: DescriptorLeafRow,
    columns: ImmutableList<DescriptorLevelColumn>,
    isEditing: Boolean,
    isFocused: Boolean,
    widths: DescriptorTableWidths,
    fixedCells: Boolean,
    stickyOffsetPx: () -> Int,
    onTextChange: (levelKey: String, text: String) -> Unit = { _, _ -> },
    onFocusChange: (hasFocus: Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    focusLevelKey: String? = null,
    onFocusRequested: () -> Unit = {},
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .onFocusChanged { onFocusChange(it.hasFocus) },
    ) {
        NameCell(
            row = row,
            modifier = Modifier
                .width(widths.firstColumn)
                .fillMaxHeight()
                .descriptorStickyCell(
                    stickyOffsetPx = stickyOffsetPx,
                    background = if (isFocused) MaterialTheme.rubricColors.warningContainer else MaterialTheme.rubricColors.raisedCard,
                )
                .descriptorCellEndBorder(borderColor),
        )
        columns.forEachIndexed { index, column ->
            val cellWidth = if (fixedCells) Modifier.width(widths.fixedCell) else Modifier.weight(1f)
            DescriptorTableCell(
                text = row.texts.getOrElse(index) { "" },
                column = column,
                criterionName = row.name,
                isEditing = isEditing,
                onTextChange = { text -> onTextChange(column.levelKey, text) },
                modifier = cellWidth.fillMaxHeight().descriptorCellEndBorder(borderColor),
                focusRequested = column.levelKey == focusLevelKey,
                onFocusRequested = onFocusRequested,
            )
        }
    }
}

@Composable
private fun NameCell(row: DescriptorLeafRow, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(
            start = if (row.isSubCriterion) SUB_CRITERION_INDENT else GRADED_DIRECTLY_INDENT,
            top = 10.dp,
            end = 10.dp,
            bottom = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = nameOrMissing(row.name),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (row.isNameMissing) colorScheme.error else colorScheme.onSurface,
        )
        Text(
            text = descriptorTableLeafMetaText(row),
            style = MaterialTheme.typography.bodySmall,
            color = if (row.isComplete) colorScheme.onSurfaceVariant else MaterialTheme.rubricColors.warning,
        )
    }
}

@Composable
private fun DescriptorTableRowPreview(darkTheme: Boolean, isEditing: Boolean, isFocused: Boolean) = AppTheme(darkTheme = darkTheme) {
    val model = DescriptorPreviewData.germanModel
    DescriptorTableRow(
        row = requireNotNull(model.leafById(DescriptorPreviewData.ACCENTS_ID)),
        columns = model.columns,
        isEditing = isEditing,
        isFocused = isFocused,
        widths = DescriptorTableWidths.Editor,
        fixedCells = false,
        stickyOffsetPx = { 0 },
    )
}

@Preview(widthDp = 1100)
@Composable
private fun DescriptorTableRowViewLightPreview() = DescriptorTableRowPreview(darkTheme = false, isEditing = false, isFocused = false)

@Preview(widthDp = 1100)
@Composable
private fun DescriptorTableRowEditFocusedDarkPreview() = DescriptorTableRowPreview(darkTheme = true, isEditing = true, isFocused = true)
