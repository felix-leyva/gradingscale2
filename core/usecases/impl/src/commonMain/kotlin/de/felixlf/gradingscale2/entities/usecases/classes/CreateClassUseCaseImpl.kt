package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricIdGenerator
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

internal class CreateClassUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val idGenerator: RubricIdGenerator,
) : CreateClassUseCase {
    override suspend fun invoke(name: String, copyMembersFromClassId: String?): Option<String> = option {
        val studentIds: PersistentList<String> = if (copyMembersFromClassId == null) {
            persistentListOf()
        } else {
            ensureNotNull(ReadCap.firstOf(schoolClassRepository.getClassById(copyMembersFromClassId))).studentIds
        }
        val created = SchoolClass(id = idGenerator(), name = name.trim(), archived = false, studentIds = studentIds)
        schoolClassRepository.upsertClass(created, emptyList()).bind()
        created.id
    }
}
