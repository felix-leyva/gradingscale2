package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationSelection
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import kotlinx.collections.immutable.ImmutableList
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
    private val getEvaluationProgress: GetEvaluationProgressUseCase,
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
        getEvaluationProgress(EvaluationSelection.OfClass(classId)).map(ClassReadModels::classEvaluations)
}
