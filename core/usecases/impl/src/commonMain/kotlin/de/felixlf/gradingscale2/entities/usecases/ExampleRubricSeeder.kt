package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.ImmutableList

/** Never fails the scales: they matter more, and the example can be imported later. */
internal class ExampleRubricSeeder(
    private val bundledExampleRubric: BundledExampleRubric,
    private val localDataDao: LocalDataDao,
    private val rubricRepository: RubricRepository,
) {
    /**
     * Only for a new install, which the caller has to know, and before its scales are written: a stop in between is repeated
     * by the next start, which then finds the example.
     */
    suspend fun seed(newInstallScales: ImmutableList<GradeScale>) {
        bundledExampleRubric.load().onSome { example ->
            if (isWithoutWork()) store(example, newInstallScales)
        }
    }

    /** Data of the replaced app belongs to a teacher who is not new. A read that fails counts as work. */
    private suspend fun isWithoutWork(): Boolean =
        localDataDao.hasUnimportedOldData().isSome { hasOldData -> !hasOldData } &&
            ReadCap.firstOf(rubricRepository.rubrics)?.isEmpty() == true

    private suspend fun store(example: BundledExample, scales: ImmutableList<GradeScale>) {
        storeOn(example, scales).onNone { Napier.w { "Failed to create the example rubric" } }
    }

    private suspend fun storeOn(example: BundledExample, scales: ImmutableList<GradeScale>): Option<String> = option {
        val scale = ensureNotNull(scales.find { it.id == example.gradeScaleId } ?: scales.firstOrNull())
        val rubric = example.rubric.toRubric(ExampleRubricId.PREINSTALLED, scale.id).bind()
        rubricRepository.upsertRubric(rubric).bind()
    }
}
