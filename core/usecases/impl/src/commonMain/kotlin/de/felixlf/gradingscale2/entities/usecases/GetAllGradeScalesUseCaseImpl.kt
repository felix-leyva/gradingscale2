package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart

internal class GetAllGradeScalesUseCaseImpl(
    private val gradeScaleRepository: GradeScaleRepository,
    private val builtInScales: BuiltInGradeScaleSeeder,
) : GetAllGradeScalesUseCase {
    /**
     * The built-in scales are created once per install, so scales the teacher deleted stay deleted, also when the list is
     * empty. If that fails the list is shown as it is, and the next collection tries again.
     */
    override fun invoke(): Flow<ImmutableList<GradeScale>> =
        gradeScaleRepository.gradeScales
            .onStart { builtInScales.createOnce() }
}
