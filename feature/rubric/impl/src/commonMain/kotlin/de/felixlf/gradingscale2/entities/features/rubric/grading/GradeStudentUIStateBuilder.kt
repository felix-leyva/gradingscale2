package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItems
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput
import de.felixlf.gradingscale2.entities.rubric.ExactPercentParser
import de.felixlf.gradingscale2.entities.rubric.GradingLevelLookup
import de.felixlf.gradingscale2.entities.rubric.MainCriterionResult
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Pure (stored evaluation, results, selection, sheet, pending writes) → UIState, split from the UIModel so every text
 * and number is unit-tested synchronously. Precedence: Missing > Loading > Unavailable > Loaded.
 */
internal object GradeStudentUIStateBuilder {
    fun build(input: GradingStateInput): GradeStudentUIState {
        val stored = input.stored
        return when {
            stored is StoredEvaluation.Missing -> GradeStudentUIState(isLoading = false, isMissing = true)
            stored !is StoredEvaluation.Found || input.results is GradingResults.Loading -> GradeStudentUIState.Loading
            else -> evaluationState(stored.evaluation, input)
        }
    }

    private fun evaluationState(evaluation: Evaluation, input: GradingStateInput): GradeStudentUIState {
        val results = (input.results as? GradingResults.Loaded)?.results
        val students = StudentStatusItems.of(evaluation, results, input.rounding, keepStudentId = input.studentId)
        val index = students.indexOfFirst { it.studentId == input.studentId }
        val student = students.getOrNull(index)
        val header = GradeStudentUIState(
            isLoading = false,
            isUnavailable = results == null,
            evaluationName = evaluation.name,
            className = evaluation.className,
            rubricName = results?.rubric?.name.orEmpty(),
            gradeScaleName = results?.gradeScale?.gradeScaleName.orEmpty(),
            studentId = input.studentId,
            studentName = student?.name,
            position = index + 1,
            students = students,
            sheet = input.sheet,
            autoAdvance = input.autoAdvance,
            axesSwapped = input.axesSwapped,
        )
        return if (results == null || student == null) header else gradingState(header, results, student.studentId, input)
    }

    private fun gradingState(
        header: GradeStudentUIState,
        results: EvaluationResults,
        studentId: String,
        input: GradingStateInput,
    ): GradeStudentUIState {
        val studentResult = results.resultForStudent(studentId)
        // A student added a moment ago is missing from results that lag behind; with no grades the calculator agrees.
        val grades = studentResult?.grades ?: persistentListOf()
        val calculated = studentResult?.result ?: RubricCalculator.calculate(results.rubric, results.gradeScale, grades)
        // The release switch, at one point: everything below shows what it is handed.
        val result = if (input.goneLevelScales != null) calculated else calculated.withoutGoneLevels()
        val leafBuilder = GradingLeafItemBuilder(results.rubric, results.gradeScale, grades)
        val percentText = { percentage: Double -> input.rounding.percentText(percentage, results.gradeScale) }
        val criteria = results.rubric.criteria
            .zip(result.mainCriteria) { main, mainResult -> criterionItem(main, mainResult, leafBuilder, percentText) }
            .toImmutableList()
        return header.copy(
            criteria = criteria,
            grid = GradingGridBuilder.build(criteria, input.axesSwapped),
            result = GradingResultSummaryBuilder.build(results.rubric, results.gradeScale, result, input.rounding),
            levelSheet = levelSheet(input.sheet, criteria, leafBuilder, results),
            saveStatus = PendingGrades.statusFor(studentId, results, input.pending),
            levelGoneNote = input.goneLevelScales?.let { GradingLevelGoneNoteBuilder.build(results.rubric, result, grades, it) },
        )
    }

    private fun criterionItem(
        main: Criterion,
        mainResult: MainCriterionResult,
        leafBuilder: GradingLeafItemBuilder,
        percentText: (Double) -> String,
    ): GradingCriterionItem {
        val showsSubtotal = !main.isLeaf
        return GradingCriterionItem(
            criterionId = main.id,
            name = main.name,
            weightText = main.weight.fractionToPercentText(),
            isGradedDirectly = main.isLeaf,
            isComplete = mainResult.isComplete,
            gradedCount = mainResult.gradedCount,
            totalCount = mainResult.totalCount,
            subtotalPercentText = mainResult.subtotalPercentage?.takeIf { showsSubtotal }?.let(percentText),
            subtotalGradeName = mainResult.subtotalGrade?.takeIf { showsSubtotal }?.namedGrade,
            leaves = main.leaves().zip(mainResult.leaves, leafBuilder::build).toImmutableList(),
            damagedCount = mainResult.damagedCount,
            levelGoneCount = mainResult.levelGoneCount,
        )
    }

    /** null when no level sheet is open or its criterion is no longer a leaf (deleted while the sheet was open). */
    private fun levelSheet(
        sheet: GradingSheet?,
        criteria: ImmutableList<GradingCriterionItem>,
        leafBuilder: GradingLeafItemBuilder,
        results: EvaluationResults,
    ): GradingLevelSheet? {
        val level = sheet as? GradingSheet.Level ?: return null
        val leaf = criteria.flatMap { it.leaves }.firstOrNull { it.criterionId == level.criterionId } ?: return null
        val input = ExactPercentParser.parse(level.percentText)
        val previewKey = (input as? ExactPercentInput.Valid)
            ?.let { GradingLevelLookup.levelFor(it.fraction, leafBuilder.levels, results.gradeScale) }
            ?.key
        return GradingLevelSheet(
            leaf = leaf,
            percentText = level.percentText,
            percentInput = input,
            previewOption = leaf.options.firstOrNull { it.levelKey == previewKey },
        )
    }
}
