package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class GetAllGradeScalesUseCaseImpl(
    private val gradeScaleRepository: GradeScaleRepository,
    private val generator: GradeScaleGenerator,
) : GetAllGradeScalesUseCase {
    private val seedMutex = Mutex()

    override fun invoke(): Flow<ImmutableList<GradeScale>> =
        gradeScaleRepository.gradeScales
            .onStart { seedIfEmpty() }

    private suspend fun seedIfEmpty() {
        if (gradeScaleRepository.gradeScales.first().isNotEmpty()) return
        seedMutex.withLock {
            if (gradeScaleRepository.gradeScales.first().isNotEmpty()) return
            // A list can also look empty because every stored scale is damaged. Without the ids nothing is seeded.
            gradeScaleRepository.getStoredGradeScaleIds().onSome { storedIds -> seedMissing(storedIds) }
        }
    }

    /** A stored id is never seeded again: that would overwrite a damaged scale and delete its grades. */
    private suspend fun seedMissing(storedIds: ImmutableSet<String>) {
        generator.getGradeScales()
            .filterNot { it.id in storedIds }
            .forEach { scale ->
                if (gradeScaleRepository.upsertGradeScale(scale).isNone()) {
                    Napier.w { "Failed to seed grade scale ${scale.id}" }
                }
            }
    }
}
