package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule
import io.github.aakira.napier.Napier

/**
 * Grades exist only in their scale, so the rubrics with one level per grade first get a copy of its levels: without their
 * order the descriptors could not be carried over to another scale. If the deletion fails after that, the copy does no
 * harm, because it is only used while the scale is gone.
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
        val levels = Levels.copyOf(gradeScale)
        val rubrics = ReadCap.firstOf(rubricRepository.rubrics).orEmpty()
        rubrics
            .filter { it.needsLevelsOf(gradeScale) }
            .forEach { rubric -> keepLevels(rubric.copy(deletedScaleLevels = levels)) }
    }

    /** A rubric that cannot be written does not stop the deletion: its texts are then gathered in one level. */
    private suspend fun keepLevels(rubric: Rubric) {
        if (rubricRepository.upsertRubric(rubric).isNone()) {
            Napier.e { "The levels of the deleted scale ${rubric.gradeScaleId} could not be kept in rubric ${rubric.id}" }
        }
    }

    /** Not a rubric of an older scale with the same id: its texts are on other grades, and it can have a copy of those. */
    private fun Rubric.needsLevelsOf(gradeScale: GradeScale): Boolean =
        gradeScaleId == gradeScale.id && levelMode == LevelMode.OnePerGrade && RubricScaleRule.belongsTo(this, gradeScale)
}
