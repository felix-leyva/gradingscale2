package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_level_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_bar_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_bar_item_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_error_above
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_error_below
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_error_exceeds
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_error_last_zero
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_help_custom
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_help_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_note_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_note_grades
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_note_no_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_note_split_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_note_splits
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_own
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_split
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_preview_uncovered
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_status_errors
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_status_none
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_status_one
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_status_ready
import de.felixlf.gradingscale2.entities.rubric.CustomLevelError
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val NOTE_SEPARATOR = " · "
private const val SPLIT_SEPARATOR = ", "
private const val PREVIEW_SPLIT_SEPARATOR = " / "
private const val PERCENT = 100

/** "92–100%" (no space before %, as in the design and #17). */
@Composable
internal fun levelRangeText(startPercent: Int, endPercent: Int): String =
    stringResource(Res.string.rubric_descriptors_level_range, startPercent, endPercent)

/** Help line under the segmented control; the grade count is the scale's own (OQ-7). */
@Composable
internal fun levelsHelpText(model: LevelsStepModel): String = when (model.mode) {
    LevelModeChoice.OnePerGrade -> pluralStringResource(
        Res.plurals.rubric_levels_help_grade,
        model.gradeCount,
        model.gradeCount,
        model.scaleName,
    )
    LevelModeChoice.Custom -> pluralStringResource(Res.plurals.rubric_levels_help_custom, model.gradeCount, model.gradeCount)
}

/** The error replaces the coverage note, matching the validator, which reports no coverage for an erroneous row. */
@Composable
internal fun customLevelNoteText(row: CustomLevelRow): String {
    val error = row.error
    if (error != null) return levelErrorText(error)
    val splits = row.splitGrades.map { grade ->
        stringResource(Res.string.rubric_levels_note_split_grade, grade.name, grade.startPercent, grade.endPercent)
    }
    val splitPart = if (splits.isEmpty()) {
        null
    } else {
        stringResource(
            Res.string.rubric_levels_note_splits,
            splits.joinToString(SPLIT_SEPARATOR),
        )
    }
    return listOfNotNull(levelRangeText(row.rangeStart, row.rangeEnd), coverageText(row.fullyCoveredGradeNames), splitPart)
        .joinToString(NOTE_SEPARATOR)
}

@Composable
private fun coverageText(gradeNames: List<String>): String = when (gradeNames.size) {
    0 -> stringResource(Res.string.rubric_levels_note_no_grade)
    1 -> stringResource(Res.string.rubric_levels_note_grade, gradeNames.first())
    else -> stringResource(Res.string.rubric_levels_note_grades, gradeNames.first(), gradeNames.last())
}

@Composable
internal fun levelErrorText(error: CustomLevelError): String = when (error) {
    is CustomLevelError.ExceedsMaximum -> stringResource(Res.string.rubric_levels_error_exceeds)
    is CustomLevelError.MustStartBelowAbove -> stringResource(
        Res.string.rubric_levels_error_below,
        error.aboveStartPercent.toWholePercent(),
    )
    is CustomLevelError.MustStartAboveBelow -> stringResource(
        Res.string.rubric_levels_error_above,
        error.belowStartPercent.toWholePercent(),
    )
    is CustomLevelError.LastLevelMustStartAtZero -> stringResource(Res.string.rubric_levels_error_last_zero)
}

@Composable
internal fun levelsStatusText(status: CustomLevelsStatus, levelCount: Int): String = when (status) {
    CustomLevelsStatus.Ready -> stringResource(Res.string.rubric_levels_status_ready, levelCount)
    CustomLevelsStatus.NoLevels -> stringResource(Res.string.rubric_levels_status_none)
    CustomLevelsStatus.OneLevel -> stringResource(Res.string.rubric_levels_status_one)
    CustomLevelsStatus.HasErrors -> stringResource(Res.string.rubric_levels_status_errors)
}

/** "Levels from 0 to 100%: Excellent 80–100%, Good 60–79%, …" — the bar is one image for screen readers. */
@Composable
internal fun levelsBarContentDescription(rows: List<CustomLevelRow>): String {
    val items = rows.map { stringResource(Res.string.rubric_levels_bar_item_cd, it.name, it.rangeStart, it.rangeEnd) }
    return stringResource(Res.string.rubric_levels_bar_cd, items.joinToString(SPLIT_SEPARATOR))
}

@Composable
internal fun gradePreviewLevelText(row: GradePreviewRow): String = when {
    row.isOwnLevel -> stringResource(Res.string.rubric_levels_preview_own, row.gradeName)
    row.isUncovered -> stringResource(Res.string.rubric_levels_preview_uncovered)
    row.isSplit -> stringResource(Res.string.rubric_levels_preview_split, row.levelNames.joinToString(PREVIEW_SPLIT_SEPARATOR))
    else -> row.levelNames.first()
}

private fun Double.toWholePercent(): Int = (this * PERCENT).roundToInt()
