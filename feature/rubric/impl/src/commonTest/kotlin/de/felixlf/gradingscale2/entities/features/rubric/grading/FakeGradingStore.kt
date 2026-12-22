package de.felixlf.gradingscale2.entities.features.rubric.grading

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The grade table behind the grading use cases. A successful write changes [grades] at once; [results] re-emits only
 * when [reflectWrites] (else the test calls [emit], modelling the SQL notification arriving later). [gate] makes the
 * next write suspend until the test completes it; [outcome] answers the others.
 */
internal class FakeGradingStore(
    initial: List<CriterionGrade> = GradingTestFixtures.boardGrades,
    var evaluation: Evaluation = GradingTestFixtures.evaluation,
) {
    val grades = MutableStateFlow(initial)
    val results = MutableStateFlow<EvaluationResults?>(GradingTestFixtures.results(initial, evaluation = evaluation))
    var reflectWrites = true
    var outcome: Option<Unit> = Some(Unit)
    val setCalls = mutableListOf<CriterionGrade>()
    val clearCalls = mutableListOf<GradeTarget>()
    private val gates = ArrayDeque<CompletableDeferred<Option<Unit>>>()

    val set = SetCriterionGradeUseCase { grade ->
        setCalls += grade
        finish { grades.value = grades.value.filterNot { it.sameLeaf(grade.studentId, grade.criterionId) } + grade }
    }

    val clear = ClearCriterionGradeUseCase { _, studentId, criterionId ->
        clearCalls += GradeTarget(studentId, criterionId)
        finish { grades.value = grades.value.filterNot { it.sameLeaf(studentId, criterionId) } }
    }

    fun gate(): CompletableDeferred<Option<Unit>> = CompletableDeferred<Option<Unit>>().also(gates::addLast)

    fun emit() {
        results.value = GradingTestFixtures.results(grades.value, evaluation = evaluation)
    }

    private suspend fun finish(apply: () -> Unit): Option<Unit> {
        val result = gates.removeFirstOrNull()?.await() ?: outcome
        if (result.isSome()) {
            apply()
            if (reflectWrites) emit()
        }
        return result
    }

    private fun CriterionGrade.sameLeaf(studentId: String, criterionId: String) =
        this.studentId == studentId && this.criterionId == criterionId
}
