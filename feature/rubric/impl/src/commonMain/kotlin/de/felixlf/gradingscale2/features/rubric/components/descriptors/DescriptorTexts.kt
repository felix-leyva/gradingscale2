package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_cell_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_cell_empty_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_cell_text_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_group_share
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_leaf_meta
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_level_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_level_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_list_total
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_open_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_placeholder
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_sheet_meta_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_sheet_meta_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_sheet_written
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_table_leaf_meta
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_table_meta_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_table_meta_level
import de.felixlf.gradingscale2.features.rubric.components.share.formatSharePercent
import org.jetbrains.compose.resources.stringResource

/** Blank names read "Name missing" so rows, headers and a11y text are never empty. */
@Composable
internal fun descriptorDisplayName(name: String): String =
    if (name.isBlank()) stringResource(Res.string.rubric_criteria_name_missing) else name

/** "40% of the final grade" (group header, list and table). */
@Composable
internal fun descriptorGroupShareText(shareOfTotal: Double): String =
    stringResource(Res.string.rubric_descriptors_group_share, formatSharePercent(shareOfTotal))

/** "10% of the final grade · 4 of 6 written" (phone leaf row). */
@Composable
internal fun descriptorLeafMetaText(row: DescriptorLeafRow): String = stringResource(
    Res.string.rubric_descriptors_leaf_meta,
    formatSharePercent(row.shareOfTotal),
    row.writtenCount,
    row.levelCount,
)

/** "10% · 4 of 6" (desktop name cell, where the column is narrow). */
@Composable
internal fun descriptorTableLeafMetaText(row: DescriptorLeafRow): String = stringResource(
    Res.string.rubric_descriptors_table_leaf_meta,
    formatSharePercent(row.shareOfTotal),
    row.writtenCount,
    row.levelCount,
)

@Composable
internal fun descriptorListTotalText(model: DescriptorEditorModel): String =
    stringResource(Res.string.rubric_descriptors_list_total, model.writtenTotal, model.cellTotal)

@Composable
internal fun descriptorOpenContentDescription(row: DescriptorLeafRow): String = stringResource(
    Res.string.rubric_descriptors_open_cd,
    descriptorDisplayName(row.name),
    row.writtenCount,
    row.levelCount,
)

@Composable
internal fun descriptorSheetMetaText(row: DescriptorLeafRow, isGradeMode: Boolean): String = stringResource(
    if (isGradeMode) Res.string.rubric_descriptors_sheet_meta_grade else Res.string.rubric_descriptors_sheet_meta_level,
    formatSharePercent(row.shareOfTotal),
)

@Composable
internal fun descriptorSheetWrittenText(row: DescriptorLeafRow): String =
    stringResource(Res.string.rubric_descriptors_sheet_written, row.writtenCount, row.levelCount)

/** "Good · 81–91%" above each sheet field. */
@Composable
internal fun descriptorLevelLabelText(column: DescriptorLevelColumn): String =
    stringResource(Res.string.rubric_descriptors_level_label, column.name, column.startPercent, column.endPercent)

/** "81–91%" under each table column header. */
@Composable
internal fun descriptorLevelRangeText(column: DescriptorLevelColumn): String =
    stringResource(Res.string.rubric_descriptors_level_range, column.startPercent, column.endPercent)

/** States what grading really shows for an empty cell: the level name (DescriptorResolver fallback). */
@Composable
internal fun descriptorPlaceholderText(column: DescriptorLevelColumn): String =
    stringResource(Res.string.rubric_descriptors_placeholder, column.name)

@Composable
internal fun descriptorTableMetaText(model: DescriptorEditorModel): String = stringResource(
    if (model.isGradeMode) Res.string.rubric_descriptors_table_meta_grade else Res.string.rubric_descriptors_table_meta_level,
    model.writtenTotal,
    model.cellTotal,
)

/**
 * "Accents, Good" (+ ", empty") so a screen reader knows the cell without seeing the headers. In view mode the label
 * replaces the cell's text, so it also says the descriptor; a field ([isEditing]) reads its own text.
 */
@Composable
internal fun descriptorCellContentDescription(
    criterionName: String,
    column: DescriptorLevelColumn,
    text: String,
    isEditing: Boolean,
): String {
    val name = descriptorDisplayName(criterionName)
    return when {
        text.isBlank() -> stringResource(Res.string.rubric_descriptors_cell_empty_cd, name, column.name)
        isEditing -> stringResource(Res.string.rubric_descriptors_cell_cd, name, column.name)
        else -> stringResource(Res.string.rubric_descriptors_cell_text_cd, name, column.name, text)
    }
}
