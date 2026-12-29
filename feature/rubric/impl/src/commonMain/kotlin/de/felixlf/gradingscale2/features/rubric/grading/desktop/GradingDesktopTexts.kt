package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_chip_final_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_chip_provisional_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_chip_provisional_grade_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_rubric
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_scale
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_share_of_parent
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_share
import de.felixlf.gradingscale2.core.ui.resources.title_grading
import de.felixlf.gradingscale2.core.ui.resources.title_path
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridHeader
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.uicomponents.classText
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SEPARATOR = " · "

/**
 * Header subtitle "Grading · Evaluations › Term 1 oral · Class 9b · Rubric “Oral exam” · Scale German grades 1–6"; blank
 * parts are dropped. The path is only text: the arrow leads back.
 */
@Composable
internal fun desktopSubtitle(uiState: GradeStudentUIState): String = listOfNotNull(
    stringResource(Res.string.title_grading),
    stringResource(Res.string.title_path, stringResource(Res.string.rubric_evaluations_title), nameOrMissing(uiState.evaluationName)),
    classText(uiState.className),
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
    return stringResource(Res.string.rubric_grading_desktop_share_of_parent, weight.localizedDecimals(), parent)
}

/** "18% of final grade". */
@Composable
internal fun shareOfFinalText(leaf: GradingGridHeader.Leaf): String =
    stringResource(Res.string.rubric_grading_share, leaf.shareText.localizedDecimals())

/** "87.7%" or "–". */
@Composable
internal fun percentOrDash(percentText: String?): String =
    percentText?.let { stringResource(Res.string.rubric_criteria_weight_percent, it.localizedDecimals()) }
        ?: stringResource(Res.string.rubric_grading_no_value)

/** Board aria of the result chip: "Final result 87.7%, grade 2" / "Provisional: 3 of 6 criteria graded, currently grade 2". */
@Composable
internal fun resultChipDescription(result: GradingResultSummary): String {
    val grade = result.gradeBadgeText
    val percent = result.percentText?.localizedDecimals()
    return when {
        result.isFinal && percent != null && grade != null -> stringResource(
            Res.string.rubric_grading_desktop_chip_final_cd,
            percent,
            grade,
        )
        grade != null ->
            pluralStringResource(
                Res.plurals.rubric_grading_desktop_chip_provisional_grade_cd,
                result.totalCount,
                result.gradedCount,
                result.totalCount,
                grade,
            )
        else -> pluralStringResource(
            Res.plurals.rubric_grading_desktop_chip_provisional_cd,
            result.totalCount,
            result.gradedCount,
            result.totalCount,
        )
    }
}
