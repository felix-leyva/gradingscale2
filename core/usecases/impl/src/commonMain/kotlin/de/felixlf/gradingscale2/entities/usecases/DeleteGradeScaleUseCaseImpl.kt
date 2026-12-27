package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.rubric.DeletedScaleLevels
import io.github.aakira.napier.Napier

/**
 * The rubrics that use the scale first get a copy of its levels ([DeletedScaleLevels]). If the deletion fails after that, the
 * copy does no harm, because it is only used while the scale is gone.
 */
internal class DeleteGradeScaleUseCaseImpl(
    private val gradeScaleRepository: GradeScaleRepository,
    private val rubricRepository: RubricRepository,
) : DeleteGradeScaleUseCase {
    override suspend fun invoke(gradeScaleId: String): Option<Unit> {
        // Capped reads: the teacher must be able to delete also when the database cannot be read.
        ReadCap.firstOf(gradeScaleRepository.getGradeScaleById(gradeScaleId))?.let { gradeScale -> keepLevelsInRubrics(gradeScale) }
        return gradeScaleRepository.deleteGradeScale(gradeScaleId)
    }

    private suspend fun keepLevelsInRubrics(gradeScale: GradeScale) {
        val rubrics = ReadCap.firstOf(rubricRepository.rubrics).orEmpty()
        rubrics.mapNotNull { DeletedScaleLevels.keepIn(it, gradeScale) }.forEach { rubric -> store(rubric) }
    }

    /** A rubric that cannot be written does not stop the deletion: its texts are then gathered in one level. */
    private suspend fun store(rubric: Rubric) {
        if (rubricRepository.upsertRubric(rubric).isNone()) {
            Napier.e { "The levels of the deleted scale ${rubric.gradeScaleId} could not be kept in rubric ${rubric.id}" }
        }
    }
}
