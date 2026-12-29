package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_copy_name
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_body_leaf
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_body_main
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_delete_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_evaluations_after_preposition
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_evaluations
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_students
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restored_scale_name
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restored_scale_name_blank
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_copied
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_gathered
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_joined
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_restored
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_split_body
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_split_title_add
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_split_title_move
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_students_after_preposition
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_scale_deleted
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_without_levels
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_use_without_scale
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_weights_in_use
import de.felixlf.gradingscale2.entities.features.rubric.editor.EvaluationBlocker
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.features.rubric.components.CriterionDeleteTarget
import de.felixlf.gradingscale2.features.rubric.components.CriterionSplit
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Plural and format helpers of the editor: the UIModel stays string-free, so composition resolves every text here. */

@Composable
internal fun evaluationsText(count: Int): String = pluralStringResource(Res.plurals.rubric_editor_in_use_evaluations, count, count)

@Composable
internal fun studentsText(count: Int): String = pluralStringResource(Res.plurals.rubric_editor_in_use_students, count, count)

@Composable
private fun evaluationsAfterPrepositionText(count: Int): String =
    pluralStringResource(Res.plurals.rubric_editor_evaluations_after_preposition, count, count)

@Composable
private fun studentsAfterPrepositionText(count: Int): String =
    pluralStringResource(Res.plurals.rubric_editor_students_after_preposition, count, count)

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
    stringResource(
        Res.string.rubric_editor_weights_in_use,
        studentsAfterPrepositionText(it.gradedStudentCount),
        evaluationsAfterPrepositionText(it.gradedEvaluationCount),
    )
}

@Composable
internal fun deleteCriterionTitle(target: CriterionDeleteTarget): String = stringResource(
    Res.string.rubric_editor_delete_title,
    criterionNameOrMissing(target.criterion.name),
)

/** Counts are this criterion's own (OQ-4): only its grades are deleted. */
@Composable
internal fun deleteCriterionBody(target: CriterionDeleteTarget, impact: CriterionGradeCount): String {
    val students = studentsAfterPrepositionText(impact.studentCount)
    val evaluations = evaluationsAfterPrepositionText(impact.evaluationCount)
    return if (target.isMain && target.subCriteriaCount > 0) {
        val subCount = target.subCriteriaCount
        pluralStringResource(Res.plurals.rubric_editor_delete_body_main, subCount, subCount, students, evaluations)
    } else {
        stringResource(Res.string.rubric_editor_delete_body_leaf, students, evaluations)
    }
}

@Composable
internal fun splitCriterionTitle(split: CriterionSplit): String = when (split) {
    is CriterionSplit.AddSub -> stringResource(Res.string.rubric_editor_split_title_add, criterionNameOrMissing(split.criterion.name))
    is CriterionSplit.MoveSub -> stringResource(
        Res.string.rubric_editor_split_title_move,
        criterionNameOrMissing(split.movedName),
        criterionNameOrMissing(split.criterion.name),
    )
}

@Composable
internal fun splitCriterionBody(split: CriterionSplit, impact: CriterionGradeCount): String = stringResource(
    Res.string.rubric_editor_split_body,
    criterionNameOrMissing(split.criterion.name),
    studentsAfterPrepositionText(impact.studentCount),
    evaluationsAfterPrepositionText(impact.evaluationCount),
)

@Composable
private fun criterionNameOrMissing(name: String): String = nameOrMissing(name.trim())

@Composable
internal fun evaluationBlockerText(blocker: EvaluationBlocker): String = when (blocker) {
    EvaluationBlocker.NoGradeScale -> stringResource(Res.string.rubric_editor_use_without_scale)
    EvaluationBlocker.LockedScaleDeleted -> stringResource(Res.string.rubric_editor_use_scale_deleted)
    EvaluationBlocker.NoValidLevels -> stringResource(Res.string.rubric_editor_use_without_levels)
}

/** A blank name stays blank, so the copy is marked "Name missing" like the original. */
@Composable
internal fun copyNameOf(name: String): String = name.trim().takeIf { it.isNotEmpty() }
    ?.let { stringResource(Res.string.rubric_editor_copy_name, it) }
    ?: name

/** The name of a deleted scale is not kept, so a restored one is called after the rubric that needs it. */
@Composable
internal fun restoredScaleNameOf(rubricName: String): String = rubricName.trim().takeIf { it.isNotEmpty() }
    ?.let { stringResource(Res.string.rubric_editor_restored_scale_name, it) }
    ?: stringResource(Res.string.rubric_editor_restored_scale_name_blank)

/** Resolved off composition, inside the scale snackbar's own coroutine (OQ-7 wording per outcome). */
internal suspend fun scaleChangedMessage(gradeScaleName: String, outcome: ScaleChangeOutcome): String = when (outcome) {
    ScaleChangeOutcome.DescriptorsCopied -> getString(Res.string.rubric_editor_scale_changed_copied, gradeScaleName)
    ScaleChangeOutcome.DescriptorsRestored -> getString(Res.string.rubric_editor_scale_changed_restored, gradeScaleName)
    is ScaleChangeOutcome.DescriptorsJoined ->
        getPluralString(Res.plurals.rubric_editor_scale_changed_joined, outcome.joinedCount, outcome.joinedCount, gradeScaleName)
    is ScaleChangeOutcome.DescriptorsGathered ->
        getString(Res.string.rubric_editor_scale_changed_gathered, outcome.levelName)
    ScaleChangeOutcome.LevelsUnchanged,
    ScaleChangeOutcome.NoDescriptors,
    -> getString(Res.string.rubric_editor_scale_changed, gradeScaleName)
}
