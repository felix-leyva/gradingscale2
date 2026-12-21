package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal class GetClassesUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
    private val evaluationRepository: EvaluationRepository,
) : GetClassesUseCase {
    override fun invoke(): Flow<ImmutableList<ClassSummary>> =
        combine(
            schoolClassRepository.getAllClasses(),
            studentRepository.getAllStudents(),
            evaluationRepository.getAllEvaluations(),
        ) { classes, students, evaluations -> ClassReadModels.summaries(classes, students, evaluations) }
            .distinctUntilChanged()
}
