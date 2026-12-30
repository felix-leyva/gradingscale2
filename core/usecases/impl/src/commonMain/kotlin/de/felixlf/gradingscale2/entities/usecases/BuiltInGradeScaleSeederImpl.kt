package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class BuiltInGradeScaleSeederImpl(
    private val gradeScaleRepository: GradeScaleRepository,
    private val generator: GradeScaleGenerator,
    private val exampleRubricSeeder: ExampleRubricSeeder,
) : BuiltInGradeScaleSeeder {
    private val seedMutex = Mutex()

    /** A read that keeps failing must not hold the list back, so it is tried a few times only. */
    override suspend fun createOnce(): Boolean = seedMutex.withLock {
        repeat(READ_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(RETRY_DELAY_MILLIS)
            createIfMissing().onSome { areCreated -> return@withLock areCreated }
        }
        Napier.w { "Cannot tell whether the built-in grade scales exist" }
        false
    }

    /** None when a read failed, and then nothing is written. A failed write is not repeated here. */
    private suspend fun createIfMissing(): Option<Boolean> = option {
        gradeScaleRepository.areBuiltInGradeScalesCreated().bind() ||
            create(gradeScaleRepository.getStoredGradeScaleIds().bind())
    }

    private suspend fun create(storedIds: ImmutableSet<String>): Boolean {
        val newInstallScales = generator.getGradeScales().toImmutableList()
        exampleRubricSeeder.seed(newInstallScales)
        val missingScales = newInstallScales.filterNot { it.id in storedIds }.toImmutableList()
        return gradeScaleRepository.createBuiltInGradeScales(missingScales)
            .onNone { Napier.w { "Failed to create the built-in grade scales" } }
            .isSome()
    }

    private companion object {
        const val READ_ATTEMPTS = 3
        const val RETRY_DELAY_MILLIS = 200L
    }
}
