package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_copy_name
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_body_leaf
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_body_main
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_evaluations
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_students
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_copied
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_restored
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_weights_in_use
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Plural and format helpers of the editor: the UIModel stays string-free, so composition resolves every text here. */

@Composable
internal fun evaluationsText(count: Int): String = pluralStringResource(Res.plurals.rubric_editor_in_use_evaluations, count, count)

@Composable
internal fun studentsText(count: Int): String = pluralStringResource(Res.plurals.rubric_editor_in_use_students, count, count)

/** "In use: 2 evaluations · 34 students graded" (graded evaluations only: only those are recalculated, OQ-5). */
@Composable
internal fun inUseTitle(usage: RubricUsage): String = stringResource(
    Res.string.rubric_editor_in_use_title,
    evaluationsText(usage.gradedEvaluationCount),
    studentsText(usage.gradedStudentCount),
)

/** #15's weights modal shows it above Apply; null while the rubric is not in use. */
@Composable
internal fun weightsInUseWarning(usage: RubricUsage?): String? = usage?.takeIf { it.isInUse }?.let {
    stringResource(Res.string.rubric_editor_weights_in_use, studentsText(it.gradedStudentCount), evaluationsText(it.gradedEvaluationCount))
}

@Composable
internal fun deleteCriterionTitle(target: CriterionDeleteTarget): String = stringResource(
    Res.string.rubric_editor_delete_title,
    target.criterion.name.trim().ifEmpty { stringResource(Res.string.rubric_criteria_name_missing) },
)

/** Counts are this criterion's own (OQ-4): only its grades are deleted. */
@Composable
internal fun deleteCriterionBody(target: CriterionDeleteTarget, impact: CriterionGradeCount): String {
    val students = studentsText(impact.studentCount)
    val evaluations = evaluationsText(impact.evaluationCount)
    return if (target.isMain && target.subCriteriaCount > 0) {
        val subCount = target.subCriteriaCount
        pluralStringResource(Res.plurals.rubric_editor_delete_body_main, subCount, subCount, students, evaluations)
    } else {
        stringResource(Res.string.rubric_editor_delete_body_leaf, students, evaluations)
    }
}

/** A blank name stays blank, so the copy is marked "Name missing" like the original. */
@Composable
internal fun copyNameOf(name: String): String = name.trim().takeIf { it.isNotEmpty() }
    ?.let { stringResource(Res.string.rubric_editor_copy_name, it) }
    ?: name

/** Resolved off composition, inside the scale snackbar's own coroutine (OQ-7 wording per outcome). */
internal suspend fun scaleChangedMessage(gradeScaleName: String, outcome: ScaleChangeOutcome): String = when (outcome) {
    ScaleChangeOutcome.DescriptorsCopied -> getString(Res.string.rubric_editor_scale_changed_copied, gradeScaleName)
    ScaleChangeOutcome.DescriptorsRestored -> getString(Res.string.rubric_editor_scale_changed_restored, gradeScaleName)
    ScaleChangeOutcome.LevelsUnchanged,
    ScaleChangeOutcome.NoDescriptors,
    -> getString(Res.string.rubric_editor_scale_changed, gradeScaleName)
}
