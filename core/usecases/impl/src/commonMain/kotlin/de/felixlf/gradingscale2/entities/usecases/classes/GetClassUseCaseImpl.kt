package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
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
internal class GetClassUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
    private val evaluationRepository: EvaluationRepository,
    private val rubricRepository: RubricRepository,
    private val getEvaluationResults: GetEvaluationResultsUseCase,
) : GetClassUseCase {
    override fun invoke(classId: String): Flow<ClassDetails?> =
        schoolClassRepository.getClassById(classId)
            .flatMapLatest { schoolClass ->
                if (schoolClass == null) {
                    flowOf(null)
                } else {
                    combine(members(schoolClass), evaluationsOf(classId)) { members, evaluations ->
                        ClassDetails(schoolClass, members, evaluations)
                    }
                }
            }
            .distinctUntilChanged()

    private fun members(schoolClass: SchoolClass): Flow<ImmutableList<StudentWithClasses>> =
        combine(studentRepository.getAllStudents(), schoolClassRepository.getAllClasses()) { students, classes ->
            ClassReadModels.members(schoolClass, students, classes)
        }

    private fun evaluationsOf(classId: String): Flow<ImmutableList<ClassEvaluation>> =
        evaluationRepository.getAllEvaluations()
            .map { evaluations -> evaluations.filter { it.classId == classId }.toImmutableList() }
            .distinctUntilChanged()
            .flatMapLatest(::classEvaluations)

    /** combine over an empty list never emits, so a class without evaluations maps to an empty list directly. */
    private fun classEvaluations(evaluations: ImmutableList<Evaluation>): Flow<ImmutableList<ClassEvaluation>> =
        if (evaluations.isEmpty()) {
            flowOf(persistentListOf())
        } else {
            combine(evaluations.map(::classEvaluation)) { rows -> rows.toImmutableList() }
        }

    private fun classEvaluation(evaluation: Evaluation): Flow<ClassEvaluation> =
        combine(rubricRepository.rubrics, getEvaluationResults(evaluation.id)) { rubrics, results ->
            ClassReadModels.classEvaluation(evaluation, rubrics, results)
        }
}
