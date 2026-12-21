package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricIdGenerator
import kotlinx.collections.immutable.toImmutableList

/** The added ids are taken from the stored before/after, so ids that were already members never reach the Undo payload. */
internal class AddClassMembersUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val idGenerator: RubricIdGenerator,
) : AddClassMembersUseCase {
    override suspend fun invoke(classId: String, studentIds: Collection<String>, newNames: Collection<String>): Option<AddedClassMembers> =
        option {
            val created = newNames.map(String::trim).filter(String::isNotEmpty).map { name -> Student(id = idGenerator(), name = name) }
            val requestedIds = (studentIds + created.map { it.id }).distinct()
            val update = schoolClassRepository.updateClass(classId, created) { schoolClass ->
                schoolClass.copy(studentIds = schoolClass.studentIds.addAll(requestedIds.filterNot { it in schoolClass.studentIds }))
            }.bind()
            val previousIds = update.before.studentIds.toSet()
            AddedClassMembers(
                classId = classId,
                addedStudentIds = update.after.studentIds.filterNot { it in previousIds }.toImmutableList(),
                createdStudents = created.toImmutableList(),
            )
        }
}
