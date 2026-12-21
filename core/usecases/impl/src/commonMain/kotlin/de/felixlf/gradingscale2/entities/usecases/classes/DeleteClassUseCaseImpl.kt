package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository

/**
 * Reads the class and its evaluation count first (both capped), so the UI gets UsedByEvaluations with the count. The
 * DAO refuses a used class on its own too, so an evaluation created in between yields WriteFailed, never a loss.
 */
internal class DeleteClassUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val evaluationRepository: EvaluationRepository,
) : DeleteClassUseCase {
    override suspend fun invoke(classId: String): Either<DeleteClassError, SchoolClass> = either {
        ensureNotNull(ReadCap.firstOf(schoolClassRepository.getClassById(classId))) { DeleteClassError.NotFound }
        val evaluations = ensureNotNull(ReadCap.firstOf(evaluationRepository.getAllEvaluations())) { DeleteClassError.NotFound }
        val evaluationCount = evaluations.count { it.classId == classId }
        ensure(evaluationCount == 0) { DeleteClassError.UsedByEvaluations(evaluationCount) }
        schoolClassRepository.deleteClass(classId).toEither { DeleteClassError.WriteFailed }.bind()
    }
}
