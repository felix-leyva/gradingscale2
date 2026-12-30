package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * The scales that a removal takes for good. Not counted by the database, which cannot know the shipped ones. They are
 * told apart as at the first sync, and a damaged scale counts: it may be the teacher's own.
 */
internal class OwnScalesCounter(
    private val gradeScaleRepository: GradeScaleRepository,
    private val generator: GradeScaleGenerator,
) {
    /** None if it cannot be told. */
    suspend fun count(): Option<Int> = option {
        val storedIds = gradeScaleRepository.getStoredGradeScaleIds().bind()
        val shipped = Option.catch { generator.getGradeScales() }.bind().associateBy { it.id }
        // The repository retries a failing read for ever, and the window which asks must not spin.
        val readable = Option.fromNullable(withTimeoutOrNull(PATIENCE) { gradeScaleRepository.gradeScales.first() }).bind()
        val untouched = readable.filter { scale -> shipped[scale.id]?.let(scale::hasContentOf) == true }.map { it.id }.toSet()
        storedIds.count { it !in untouched }
    }

    private companion object {
        val PATIENCE = 3.seconds
    }
}

/** The place in the list is not compared: it differs between installs. */
private fun GradeScale.hasContentOf(other: GradeScale): Boolean =
    gradeScaleName == other.gradeScaleName && totalPoints == other.totalPoints && gradeContents() == other.gradeContents()

/** Without what a grade repeats of its scale. */
private fun GradeScale.gradeContents(): Set<Grade> = grades.map { it.copy(idOfGradeScale = "", nameOfScale = "") }.toSet()
