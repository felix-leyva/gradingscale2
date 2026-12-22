package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetStudentDetailsUseCaseImpl(
    private val studentRepository: StudentRepository,
    private val schoolClassRepository: SchoolClassRepository,
    private val evaluationRepository: EvaluationRepository,
    private val rubricRepository: RubricRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val getEvaluationResults: GetEvaluationResultsUseCase,
) : GetStudentDetailsUseCase {
    override fun invoke(studentId: String): Flow<StudentDetails?> =
        studentRepository.getStudentById(studentId)
            .flatMapLatest { student ->
                if (student == null) {
                    flowOf(null)
                } else {
                    combine(classesOf(studentId), evaluationsOf(studentId)) { classes, evaluations ->
                        StudentDetails(student, classes, evaluations)
                    }
                }
            }
            .distinctUntilChanged()

    private fun classesOf(studentId: String): Flow<ImmutableList<ClassRef>> =
        schoolClassRepository.getAllClasses().map { classes -> StudentClassIndex.classRefsOf(studentId, classes) }

    private fun evaluationsOf(studentId: String): Flow<ImmutableList<StudentEvaluationSummary>> =
        evaluationRepository.getAllEvaluations()
            .map { evaluations -> ClassReadModels.evaluationsOfStudent(evaluations, studentId) }
            .distinctUntilChanged()
            .flatMapLatest { evaluations -> summaries(evaluations, studentId) }

    /** Left without a grade: hidden like on the evaluation's own screens. [status] null = unknown, so nothing is hidden. */
    private fun StudentEvaluationSummary.isListed(): Boolean = !leftClass || hasGrades || status == null

    /** combine over an empty list never emits, so a student on no roster maps to an empty list directly. */
    private fun summaries(evaluations: ImmutableList<Evaluation>, studentId: String): Flow<ImmutableList<StudentEvaluationSummary>> =
        if (evaluations.isEmpty()) {
            flowOf(persistentListOf())
        } else {
            combine(evaluations.map { summary(it, studentId) }) { rows -> rows.filter { it.isListed() }.toImmutableList() }
        }

    private fun summary(evaluation: Evaluation, studentId: String): Flow<StudentEvaluationSummary> =
        combine(
            rubricRepository.rubrics,
            getEvaluationResults(evaluation.id),
            criterionGradeRepository.getGradesForStudent(evaluation.id, studentId),
        ) { rubrics, results, grades -> ClassReadModels.studentEvaluation(evaluation, studentId, rubrics, results, grades) }
}
