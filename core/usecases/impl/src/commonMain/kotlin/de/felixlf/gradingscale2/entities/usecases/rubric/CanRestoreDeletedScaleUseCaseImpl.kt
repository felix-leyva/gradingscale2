package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal class CanRestoreDeletedScaleUseCaseImpl(
    private val sourcesReader: DeletedScaleSourcesReader,
    private val gradeScaleRepository: GradeScaleRepository,
) : CanRestoreDeletedScaleUseCase {
    override fun invoke(rubricId: String): Flow<Boolean> =
        combine(sourcesReader.observe(rubricId), gradeScaleRepository.gradeScales) { sources, scales ->
            val restorable = sources?.rebuild(fallbackName = "")
            restorable != null && scales.none { it.id == restorable.scale.id }
        }.distinctUntilChanged()
}
