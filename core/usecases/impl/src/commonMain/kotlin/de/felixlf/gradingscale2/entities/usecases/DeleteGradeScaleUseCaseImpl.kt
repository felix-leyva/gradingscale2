package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import arrow.core.toOption
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.rubric.DeletedScaleLevels
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.map

/**
 * The rubrics that use the scale first get a copy of its levels ([DeletedScaleLevels]). Their grades can only come back with
 * that copy, so without it (a read that timed out, a write that failed) the scale stays. If the deletion fails after that,
 * the copy does no harm, because it is only used while the scale is gone.
 */
internal class DeleteGradeScaleUseCaseImpl(
    private val gradeScaleRepository: GradeScaleRepository,
    private val rubricRepository: RubricRepository,
) : DeleteGradeScaleUseCase {
    override suspend fun invoke(gradeScaleId: String): Option<Unit> = option {
        // The inner Option is None for a scale that is missing or damaged: that one has no levels to keep and can be deleted.
        val stored = ReadCap.firstOf(gradeScaleRepository.getGradeScaleById(gradeScaleId).map { it.toOption() }).toOption().bind()
        stored.onSome { gradeScale -> keepLevelsInRubrics(gradeScale).bind() }
        gradeScaleRepository.deleteGradeScale(gradeScaleId).bind()
    }

    private suspend fun keepLevelsInRubrics(gradeScale: GradeScale): Option<Unit> = option {
        val rubrics = ReadCap.firstOf(rubricRepository.rubrics).toOption().bind()
        rubrics.mapNotNull { DeletedScaleLevels.keepIn(it, gradeScale) }.forEach { rubric -> store(rubric).bind() }
    }

    private suspend fun store(rubric: Rubric): Option<String> = rubricRepository.upsertRubric(rubric).onNone {
        Napier.e { "The levels of the scale ${rubric.gradeScaleId} could not be kept in rubric ${rubric.id}, so it is not deleted" }
    }
}
