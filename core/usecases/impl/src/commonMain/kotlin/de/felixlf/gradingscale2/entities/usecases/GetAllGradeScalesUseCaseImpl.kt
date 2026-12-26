package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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
            .onStart { createBuiltInScalesOnce() }

    /**
     * Once per install, so scales the teacher deleted stay deleted, also when the list is empty. A read that keeps failing
     * must not hold the list back: the next collection tries again.
     */
    private suspend fun createBuiltInScalesOnce() = seedMutex.withLock {
        repeat(READ_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(RETRY_DELAY_MILLIS)
            if (createIfMissing().isSome()) return@withLock
        }
        Napier.w { "Cannot tell whether the built-in grade scales exist" }
    }

    /** None when a read failed, and then nothing is written. A failed write is not repeated here. */
    private suspend fun createIfMissing(): Option<Unit> = option {
        if (!gradeScaleRepository.areBuiltInGradeScalesCreated().bind()) {
            create(gradeScaleRepository.getStoredGradeScaleIds().bind())
        }
    }

    private suspend fun create(storedIds: ImmutableSet<String>) {
        val missingScales = generator.getGradeScales().filterNot { it.id in storedIds }.toImmutableList()
        gradeScaleRepository.createBuiltInGradeScales(missingScales)
            .onNone { Napier.w { "Failed to create the built-in grade scales" } }
    }

    private companion object {
        const val READ_ATTEMPTS = 3
        const val RETRY_DELAY_MILLIS = 200L
    }
}
