package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricIdGenerator
import kotlinx.collections.immutable.toImmutableList

/** The added ids come from the write itself, so ids that were already members never reach the Undo payload. */
internal class AddClassMembersUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val idGenerator: RubricIdGenerator,
) : AddClassMembersUseCase {
    override suspend fun invoke(classId: String, studentIds: Collection<String>, newNames: Collection<String>): Option<AddedClassMembers> =
        option {
            val created = newNames.map(String::trim).filter(String::isNotEmpty).map { name -> Student(id = idGenerator(), name = name) }
            val requestedIds = (studentIds + created.map { it.id }).distinct()
            val addedIds = schoolClassRepository.addMembers(classId, requestedIds, created).bind()
            AddedClassMembers(
                classId = classId,
                addedStudentIds = addedIds,
                createdStudents = created.toImmutableList(),
            )
        }
}
