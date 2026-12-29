package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import arrow.core.toOption
import de.felixlf.gradingscale2.entities.daos.RestoreGradeScaleResult
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.rubric.RestorableScale
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.map

internal class RestoreDeletedScaleUseCaseImpl(
    private val sourcesReader: DeletedScaleSourcesReader,
    private val gradeScaleRepository: GradeScaleRepository,
) : RestoreDeletedScaleUseCase {
    override suspend fun invoke(rubricId: String, fallbackName: String): Either<RestoreScaleError, RestorableScale> = either {
        // As an Option, because null from ReadCap is a timeout and not a missing rubric.
        val sources = ensureNotNull(ReadCap.firstOf(sourcesReader.observe(rubricId).map { it.toOption() })) { RestoreScaleError.ReadFailed }
        val rebuilt = ensureNotNull(sources.getOrNull()?.rebuild(fallbackName)) { RestoreScaleError.NothingToRestore }
        val storedScales = ensureNotNull(ReadCap.firstOf(gradeScaleRepository.gradeScales)) { RestoreScaleError.ReadFailed }
        val restorable = rebuilt.copy(scale = rebuilt.scale.withFreeName(storedScales.map { it.gradeScaleName }.toSet()))
        when (gradeScaleRepository.restoreGradeScale(restorable.scale)) {
            RestoreGradeScaleResult.Restored -> restorable
            RestoreGradeScaleResult.IdTaken -> raise(RestoreScaleError.ScaleExists)
            RestoreGradeScaleResult.Failed -> raise(RestoreScaleError.WriteFailed)
        }
    }

    private fun GradeScale.withFreeName(takenNames: Set<String>): GradeScale {
        val numberedNames = generateSequence(2) { it + 1 }.map { number -> "$gradeScaleName ($number)" }
        val freeName = (sequenceOf(gradeScaleName) + numberedNames).first { it !in takenNames }
        return copy(gradeScaleName = freeName, grades = grades.map { it.copy(nameOfScale = freeName) }.toPersistentList())
    }
}
