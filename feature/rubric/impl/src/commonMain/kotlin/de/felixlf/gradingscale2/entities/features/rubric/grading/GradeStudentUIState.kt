package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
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
    val className: String = "",
    /** Desktop subtitle parts ("Rubric “Oral exam” · Scale German grades 1–6"); blank until the results are loaded. */
    val rubricName: String = "",
    val gradeScaleName: String = "",
    val studentId: String? = null,
    /** null = the student is not (or no longer) in the evaluation, incl. an evaluation without students. */
    val studentName: String? = null,
    /** 1-based position in [students]; 0 when [studentName] is null. */
    val position: Int = 0,
    /** In RosterOrder, which Previous / Next follow too; a leaver without a grade is listed only while they are open. */
    val students: ImmutableList<StudentStatusItem> = persistentListOf(),
    val criteria: ImmutableList<GradingCriterionItem> = persistentListOf(),
    val result: GradingResultSummary? = null,
    val sheet: GradingSheet? = null,
    /** Derived from [sheet] and [criteria] so the level sheet needs no lookups in composition. */
    val levelSheet: GradingLevelSheet? = null,
    val autoAdvance: Boolean = true,
    val saveStatus: GradingSaveStatus = GradingSaveStatus.Saved,
    /** What the save state may add about sync; [saveStatus] wins over it unless everything is saved. */
    val syncWord: SyncWord = SyncWord.Unsaid,
    /** Effective "Swap axes" (#23): levels in rows instead of criteria. */
    val axesSwapped: Boolean = false,
    /** The desktop grid; null in every state that shows no grading, and for a rubric without leaves. */
    val grid: GradingGrid? = null,
    /** The footnote under the cards while the open student has a grade whose level is gone. */
    val levelGoneNote: GradingLevelGoneNote? = null,
) {
    /** "Saving…" and "Not saved" always win over a sync word. */
    val shownSyncWord: SyncWord = if (saveStatus == GradingSaveStatus.Saved) syncWord else SyncWord.Unsaid

    val isEvaluationNameMissing: Boolean = evaluationName.isBlank()
    val studentCount: Int = students.size
    private val hasResults: Boolean = !isLoading && !isMissing && !isUnavailable

    /** Previous / next need loaded results and someone to switch to (OQ-8: disabled with one student). */
    val canSwitchStudent: Boolean = hasResults && studentCount > 1
    val canOpenStudentSheet: Boolean = hasResults && studentCount > 0

    /** null while any status is unknown (EvaluationUIState.doneCount rule). */
    val doneCount: Int? = students.takeIf { list -> list.none { it.status == null } }?.count { it.isDone }

    /** Criteria and result bar are shown; every other state is one centred message under the header. */
    val showsGrading: Boolean = hasResults && studentName != null && criteria.isNotEmpty()

    /**
     * A sheet the desktop layout never shows (OQ-5): the screen closes it when the window widens, else a grid click would
     * silently move the hidden level sheet by auto-advance. The student sheet stays: it is the desktop dropdown.
     */
    val hasPhoneOnlySheet: Boolean = sheet is GradingSheet.Level || sheet is GradingSheet.Calculation

    companion object {
        val Loading = GradeStudentUIState(isLoading = true)
    }
}
