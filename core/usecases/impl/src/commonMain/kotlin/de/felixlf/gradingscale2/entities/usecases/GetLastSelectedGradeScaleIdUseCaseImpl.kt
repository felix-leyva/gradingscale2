package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import kotlinx.coroutines.flow.first

internal class GetLastSelectedGradeScaleIdUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
    private val gradeScaleRepository: GradeScaleRepository,
) : GetLastSelectedGradeScaleIdUseCase {
    override suspend fun invoke(): String? {
        val savedId = preferencesRepository.getLastSelectedGradeScaleId().first()?.takeIf { it.isNotBlank() }
        return if (savedId != null && OLD_BUILT_IN_ID.matches(savedId)) currentIdOf(savedId) else savedId
    }

    /**
     * The database migration gave built-in scales new ids, but preferences are stored outside of the database. A scale
     * that still has the old id is the teacher's own one.
     */
    private suspend fun currentIdOf(savedId: String): String {
        val storedIds = gradeScaleRepository.getStoredGradeScaleIds().getOrNull().orEmpty()
        val builtInId = "$BUILT_IN_ID_PREFIX$savedId"
        return if (savedId !in storedIds && builtInId in storedIds) builtInId else savedId
    }

    private companion object {
        const val BUILT_IN_ID_PREFIX = "builtin-"
        val OLD_BUILT_IN_ID = Regex("[0-9]")
    }
}
