package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Continuous screen state for phone (#22) and desktop (#23). Every number comes from the RubricResult that
 * GetEvaluationResultsUseCase computed with RubricCalculator; the builder only formats. Texts are stored without "%"
 * so string resources keep the sign (StudentStatusItem convention).
 */
internal data class GradeStudentUIState(
    val isLoading: Boolean,
    /** The evaluation was deleted → "This evaluation no longer exists." */
    val isMissing: Boolean = false,
    /** Evaluation found but its rubric or scale is gone; never while the results are still loading. */
    val isUnavailable: Boolean = false,
    val evaluationName: String = "",
    val groupName: String = "",
    val studentId: String? = null,
    /** null = the student is not (or no longer) in the evaluation, incl. an evaluation without students. */
    val studentName: String? = null,
    /** 1-based position in the evaluation; 0 when [studentName] is null. */
    val position: Int = 0,
    val students: ImmutableList<StudentStatusItem> = persistentListOf(),
    val criteria: ImmutableList<GradingCriterionItem> = persistentListOf(),
    val result: GradingResultSummary? = null,
    val sheet: GradingSheet? = null,
    /** Derived from [sheet] and [criteria] so the level sheet needs no lookups in composition. */
    val levelSheet: GradingLevelSheet? = null,
    val autoAdvance: Boolean = true,
    val saveStatus: GradingSaveStatus = GradingSaveStatus.Saved,
) {
    val isEvaluationNameMissing: Boolean = evaluationName.isBlank()
    val studentCount: Int = students.size
    private val hasResults: Boolean = !isLoading && !isMissing && !isUnavailable

    /** Previous / next need loaded results and someone to switch to (OQ-8: disabled with one student). */
    val canSwitchStudent: Boolean = hasResults && studentCount > 1
    val canOpenStudentSheet: Boolean = hasResults && studentCount > 0

    /** null while any status is unknown (EvaluationUIState.doneCount rule). */
    val doneCount: Int? = students.takeIf { list -> list.none { it.status == null } }?.count { it.isDone }

    /** A rubric without leaves cannot be graded: "This rubric has no criteria to grade yet." */
    val hasNoCriteria: Boolean = hasResults && studentName != null && criteria.isEmpty()

    /** Criteria and result bar are shown; every other state is one centred message under the header. */
    val showsGrading: Boolean = hasResults && studentName != null && criteria.isNotEmpty()

    companion object {
        val Loading = GradeStudentUIState(isLoading = true)
    }
}
