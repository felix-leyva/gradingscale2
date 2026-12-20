package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_chip_final_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_chip_provisional_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_chip_provisional_grade_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_rubric
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_scale
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_share_of_parent
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_share
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridHeader
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.features.rubric.evaluations.groupText
import org.jetbrains.compose.resources.stringResource

private const val SEPARATOR = " · "

/** Header subtitle "Class 9b · Rubric “Oral exam” · Scale German grades 1–6"; blank parts are dropped. */
@Composable
internal fun desktopSubtitle(uiState: GradeStudentUIState): String = listOfNotNull(
    groupText(uiState.groupName),
    uiState.rubricName.ifBlank { null }?.let { stringResource(Res.string.rubric_grading_desktop_rubric, it) },
    uiState.gradeScaleName.ifBlank { null }?.let { stringResource(Res.string.rubric_grading_desktop_scale, it) },
).joinToString(SEPARATOR)

/** "92–100%" under a level. */
@Composable
internal fun levelRangeText(level: GradingGridHeader.Level): String =
    stringResource(Res.string.rubric_grading_option_range, level.startPercent, level.endPercent)

/** "60% of Vocabulary" for a sub-criterion; null for a directly graded main. */
@Composable
internal fun shareOfParentText(leaf: GradingGridHeader.Leaf): String? {
    val parent = leaf.parentName ?: return null
    val weight = leaf.weightInParentText ?: return null
    return stringResource(Res.string.rubric_grading_desktop_share_of_parent, weight, parent)
}

/** "18% of final grade". */
@Composable
internal fun shareOfFinalText(leaf: GradingGridHeader.Leaf): String = stringResource(Res.string.rubric_grading_share, leaf.shareText)

/** "87.7%" or "–". */
@Composable
internal fun percentOrDash(percentText: String?): String =
    percentText?.let { stringResource(Res.string.rubric_criteria_weight_percent, it) } ?: stringResource(Res.string.rubric_grading_no_value)

/** Board aria of the result chip: "Final result 87.7%, grade 2" / "Provisional: 3 of 6 criteria graded, currently grade 2". */
@Composable
internal fun resultChipDescription(result: GradingResultSummary): String {
    val grade = result.gradeBadgeText
    val percent = result.percentText
    return when {
        result.isFinal && percent != null && grade != null -> stringResource(
            Res.string.rubric_grading_desktop_chip_final_cd,
            percent,
            grade,
        )
        grade != null ->
            stringResource(Res.string.rubric_grading_desktop_chip_provisional_grade_cd, result.gradedCount, result.totalCount, grade)
        else -> stringResource(Res.string.rubric_grading_desktop_chip_provisional_cd, result.gradedCount, result.totalCount)
    }
}
