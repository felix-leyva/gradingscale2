package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class FakeRubricStateHolder {
    val snapshot = MutableStateFlow(FakeRubricSnapshot())
    var shouldFail = false

    /** Names of the DAO writes that reached the fake (also when refused), so tests can count "exactly one write". */
    val writes = mutableListOf<String>()

    fun reset() {
        snapshot.value = FakeRubricSnapshot()
        shouldFail = false
        writes.clear()
    }

    /** Test setup without going through a DAO (no write is recorded): adds or replaces the class and its students. */
    fun seedClass(classId: String, name: String, vararg students: Student) {
        snapshot.update { current ->
            val ids = students.map { it.id }.toSet()
            current.copy(
                students = (current.students.filterNot { it.id in ids } + students).toImmutableList(),
                classes = (current.classes.filterNot { it.id == classId } + SchoolClass(classId, name, studentIds = ids.toPersistentList()))
                    .toImmutableList(),
            )
        }
    }

    fun canonicalizeDescriptors(
        rubricId: String,
        descriptors: List<Descriptor>,
        validLeafIds: Set<String>,
    ): PersistentList<Descriptor> =
        descriptors
            .filter { it.criterionId in validLeafIds }
            .map { it.copy(rubricId = rubricId) }
            .associateBy { it.criterionId to it.levelKey }
            .values
            .sortedWith(compareBy(Descriptor::criterionId, Descriptor::levelKey))
            .toPersistentList()
}
