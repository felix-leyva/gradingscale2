package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput
import de.felixlf.gradingscale2.entities.rubric.ExactPercentParser
import de.felixlf.gradingscale2.entities.rubric.GradingLevelLookup
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The grade-writing commands of the grading screen, in the board's order: begin the write (InFlight at once), move the
 * sheet with a transition that already counts it, then launch the serial commit. Split from the UIModel, which only
 * resolves the target and routes commands.
 */
internal class GradingWriteCommands(
    private val scope: CoroutineScope,
    private val writer: GradeWriter,
    private val sheet: MutableStateFlow<GradingSheet?>,
    /** Effective auto-advance, read at command time (the screen's own toggle wins over the preference). */
    private val autoAdvance: () -> Boolean,
) {
    /** Ignored for a key that is not one of the rubric's levels. */
    fun chooseLevel(target: GradingCommandTarget, levelKey: String) {
        if (target.levels.none { it.key == levelKey }) return
        write(target, target.grade(levelKey, exactPercent = null))
    }

    /** Ignored unless [percentText] parses. */
    fun applyExactPercent(target: GradingCommandTarget, percentText: String) {
        val fraction = (ExactPercentParser.parse(percentText) as? ExactPercentInput.Valid)?.fraction ?: return
        writeExact(target, fraction)
    }

    fun setQuickPercent(target: GradingCommandTarget, percent: QuickPercent) = writeExact(target, percent.fraction)

    fun clear(target: GradingCommandTarget) {
        val write = writer.begin(target.results.evaluation.id, target.gradeTarget, expected = null)
        sheet.update { GradingSheetTransitions.afterClear(it, target.criterionId) }
        scope.launch { writer.commit(write) }
    }

    /** Stored under the level GradingLevelLookup gives the value; ignored for a rubric without levels. */
    private fun writeExact(target: GradingCommandTarget, fraction: Double) {
        val level = GradingLevelLookup.levelFor(fraction, target.levels, target.results.gradeScale) ?: return
        write(target, target.grade(level.key, exactPercent = fraction))
    }

    private fun write(target: GradingCommandTarget, grade: CriterionGrade) {
        val write = writer.begin(grade.evaluationId, target.gradeTarget, grade)
        val expectedGraded = PendingGrades.expectedGradedLeafIds(target.studentId, target.results, writer.pending.value.values)
        val advance = autoAdvance()
        sheet.update { GradingSheetTransitions.afterChoice(it, target.criterionId, advance, target.results.rubric, expectedGraded) }
        scope.launch { writer.commit(write) }
    }
}
