package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
internal class DeleteStudentUseCaseImpl(
    private val studentRepository: StudentRepository,
    private val evaluationRepository: EvaluationRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
) : DeleteStudentUseCase {
    override suspend fun invoke(studentId: String, confirmedGradedEvaluations: Int): Either<DeleteStudentError, DeletedStudent> =
        either {
            ensureNotNull(ReadCap.firstOf(studentRepository.getStudentById(studentId))) { DeleteStudentError.NotFound }
            val gradedEvaluationCount = ensureNotNull(ReadCap.firstOf(gradedEvaluationCount(studentId))) { DeleteStudentError.NotFound }
            ensure(gradedEvaluationCount <= confirmedGradedEvaluations) { DeleteStudentError.NeedsConfirmation(gradedEvaluationCount) }
            studentRepository.deleteStudent(studentId).toEither { DeleteStudentError.WriteFailed }.bind()
        }

    /** One capped read for the whole count path: rosters listing the student, then their grades. */
    private fun gradedEvaluationCount(studentId: String): Flow<Int> =
        evaluationRepository.getAllEvaluations().flatMapLatest { evaluations ->
            val evaluationIds = ClassReadModels.evaluationsOfStudent(evaluations, studentId).map { it.id }
            if (evaluationIds.isEmpty()) {
                flowOf(0)
            } else {
                criterionGradeRepository.getGradesForEvaluations(evaluationIds)
                    .map { grades -> ClassReadModels.gradedEvaluationCount(grades, studentId) }
            }
        }
}
