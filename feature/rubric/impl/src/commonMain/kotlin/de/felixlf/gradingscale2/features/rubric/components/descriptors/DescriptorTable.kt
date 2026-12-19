package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_editing_banner
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_table_footnote
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val FRAME_SHAPE = RoundedCornerShape(12.dp)
private val TABLE_GROUP_HEADER_PADDING = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/**
 * Stateless desktop table. A single rememberScrollState() + horizontalScroll wraps all rows when
 * model.scrollsHorizontally. Sticky first-column cells (header, group label, name cell) are offset by scroll.value in
 * the layout phase (Modifier.offset { IntOffset(...) }) with zIndex + opaque background, so each row stays one Row
 * and row heights line up while text areas grow. Rows sit in a plain Column (bounded leaf count) and DescriptorTable
 * applies verticalScroll(rememberScrollState()) itself; the host only bounds its height and must not wrap it in
 * another verticalScroll. [focusCell] (wizard "Fill in") is focused once and scrolled into view in both directions.
 */
@Composable
internal fun DescriptorTable(
    model: DescriptorEditorModel,
    mode: DescriptorTableMode,
    isEditing: Boolean,
    focusedCriterionId: String?,
    onEditingChange: (Boolean) -> Unit = {},
    onTextChange: (DescriptorEdit) -> Unit = {},
    onRowFocusChange: (criterionId: String, hasFocus: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    widths: DescriptorTableWidths = DescriptorTableWidths.Editor,
    focusCell: DescriptorCell? = null,
    onFocusRequested: () -> Unit = {},
) {
    val isEditorMode = mode == DescriptorTableMode.EditorToggle
    val cellsEditable = !isEditorMode || isEditing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isEditorMode) {
            DescriptorTableHeader(model = model, isEditing = isEditing, onEditingChange = onEditingChange)
            if (isEditing) EditingBanner()
        }
        TableFrame(
            model = model,
            widths = widths,
            cellsEditable = cellsEditable,
            focusedCriterionId = focusedCriterionId,
            onTextChange = onTextChange,
            onRowFocusChange = onRowFocusChange,
            modifier = Modifier.weight(1f, fill = false),
            focusCell = focusCell,
            onFocusRequested = onFocusRequested,
        )
        if (isEditorMode) {
            Text(
                text = stringResource(Res.string.rubric_descriptors_table_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditingBanner() {
    Text(
        text = stringResource(Res.string.rubric_descriptors_editing_banner),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun TableFrame(
    model: DescriptorEditorModel,
    widths: DescriptorTableWidths,
    cellsEditable: Boolean,
    focusedCriterionId: String?,
    onTextChange: (DescriptorEdit) -> Unit,
    onRowFocusChange: (criterionId: String, hasFocus: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    focusCell: DescriptorCell? = null,
    onFocusRequested: () -> Unit = {},
) {
    val horizontalScrollState = rememberScrollState()
    val fixedCells = model.scrollsHorizontally
    val stickyOffsetPx: () -> Int = { if (fixedCells) horizontalScrollState.value else 0 }
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(FRAME_SHAPE)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(width = 1.dp, color = dividerColor, shape = FRAME_SHAPE)
            .verticalScroll(rememberScrollState())
            .sidewaysScrollIf(fixedCells, horizontalScrollState),
    ) {
        Column(modifier = if (fixedCells) Modifier.width(innerWidth(model, widths)) else Modifier.fillMaxWidth()) {
            DescriptorTableHeaderRow(columns = model.columns, widths = widths, fixedCells = fixedCells, stickyOffsetPx = stickyOffsetPx)
            HorizontalDivider(thickness = 1.dp, color = dividerColor)
            model.groups.forEach { group ->
                if (group.hasHeader) {
                    DescriptorGroupHeader(
                        group = group,
                        contentPadding = TABLE_GROUP_HEADER_PADDING,
                        modifier = Modifier
                            .fillMaxWidth()
                            .descriptorStickyCell(stickyOffsetPx, MaterialTheme.colorScheme.surfaceContainerLow),
                    )
                    HorizontalDivider(thickness = 1.dp, color = dividerColor)
                }
                group.leaves.forEach { row ->
                    key(row.criterionId) {
                        DescriptorTableRow(
                            row = row,
                            columns = model.columns,
                            isEditing = cellsEditable,
                            isFocused = cellsEditable && row.criterionId == focusedCriterionId,
                            widths = widths,
                            fixedCells = fixedCells,
                            stickyOffsetPx = stickyOffsetPx,
                            onTextChange = { levelKey, text -> onTextChange(DescriptorEdit(row.criterionId, levelKey, text)) },
                            onFocusChange = { hasFocus -> onRowFocusChange(row.criterionId, hasFocus) },
                            focusLevelKey = focusCell?.takeIf { it.criterionId == row.criterionId }?.levelKey,
                            onFocusRequested = onFocusRequested,
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = dividerColor)
                }
            }
        }
    }
}

private fun Modifier.sidewaysScrollIf(enabled: Boolean, state: ScrollState): Modifier =
    if (enabled) horizontalScroll(state) else this

private fun innerWidth(model: DescriptorEditorModel, widths: DescriptorTableWidths): Dp =
    widths.firstColumn + widths.fixedCell * model.columns.size

@Composable
private fun DescriptorTablePreview(
    darkTheme: Boolean,
    model: DescriptorEditorModel,
    mode: DescriptorTableMode,
    isEditing: Boolean,
    widths: DescriptorTableWidths = DescriptorTableWidths.Editor,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        DescriptorTable(
            model = model,
            mode = mode,
            isEditing = isEditing,
            focusedCriterionId = DescriptorPreviewData.ACCENTS_ID,
            widths = widths,
            modifier = Modifier.padding(24.dp),
        )
    }
}

@Preview(widthDp = 1100, heightDp = 900)
@Composable
private fun DescriptorTableGermanViewLightPreview() =
    DescriptorTablePreview(
        darkTheme = false,
        model = DescriptorPreviewData.germanModel,
        mode = DescriptorTableMode.EditorToggle,
        isEditing = false,
    )

@Preview(widthDp = 1100, heightDp = 900)
@Composable
private fun DescriptorTableGermanEditDarkPreview() =
    DescriptorTablePreview(
        darkTheme = true,
        model = DescriptorPreviewData.germanModel,
        mode = DescriptorTableMode.EditorToggle,
        isEditing = true,
    )

@Preview(widthDp = 1100, heightDp = 900)
@Composable
private fun DescriptorTablePointsScrollLightPreview() =
    DescriptorTablePreview(
        darkTheme = false,
        model = DescriptorPreviewData.pointsModel,
        mode = DescriptorTableMode.EditorToggle,
        isEditing = false,
    )

@Preview(widthDp = 1100, heightDp = 900)
@Composable
private fun DescriptorTableWizardCustomDarkPreview() = DescriptorTablePreview(
    darkTheme = true,
    model = DescriptorPreviewData.customModel,
    mode = DescriptorTableMode.AlwaysEdit,
    isEditing = false,
    widths = DescriptorTableWidths.Wizard,
)
