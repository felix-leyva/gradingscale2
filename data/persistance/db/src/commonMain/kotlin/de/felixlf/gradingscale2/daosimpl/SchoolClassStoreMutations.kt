package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.toPersistentList

/** Pure class transforms for the KStore backend; same validation and roster effects as SchoolClassSyncExecutor. */
internal object SchoolClassStoreMutations {
    /** None (nothing changes) for an invalid class, an existing new-student id, or an unknown member. */
    fun upsertClass(
        current: RubricStoreData,
        schoolClass: SchoolClass,
        newStudents: Collection<Student>,
    ): Option<RubricStoreData> = option {
        ensure(SchoolClassStructureValidator.isValid(schoolClass, newStudents))
        val knownIds = current.students.map { it.id }.toSet()
        ensure(newStudents.none { it.id in knownIds })
        val withStudents = current.copy(students = current.students.addAll(newStudents))
        val allIds = knownIds + newStudents.map { it.id }
        ensure(schoolClass.studentIds.all { it in allIds })
        val storedIds = current.classes.firstOrNull { it.id == schoolClass.id }?.studentIds.orEmpty()
        val withClass = withStudents.copy(classes = replaceOrAppend(current.classes, schoolClass).toPersistentList())
        RosterStoreMutations.syncClassMembership(
            current = withClass,
            classId = schoolClass.id,
            addedIds = schoolClass.studentIds - storedIds.toSet(),
            removedIds = storedIds - schoolClass.studentIds.toSet(),
        )
    }

    /** Refused while an evaluation uses the class (§5.2) or when it does not exist; its students stay stored. */
    fun deleteClass(current: RubricStoreData, classId: String): Option<RubricStoreData> {
        val inUse = current.evaluations.any { it.classId == classId }
        if (inUse || current.classes.none { it.id == classId }) return None
        return Some(current.copy(classes = current.classes.filterNot { it.id == classId }.toPersistentList()))
    }

    /** A leaving member keeps graded roster rows (leftClass) in the class's evaluations. */
    fun removeMember(current: RubricStoreData, classId: String, studentId: String): RubricStoreData {
        val classes = current.classes.map { schoolClass ->
            if (schoolClass.id == classId) schoolClass.copy(studentIds = schoolClass.studentIds.remove(studentId)) else schoolClass
        }
        return RosterStoreMutations.syncClassMembership(
            current = current.copy(classes = classes.toPersistentList()),
            classId = classId,
            addedIds = emptyList(),
            removedIds = listOf(studentId),
        )
    }

    private fun replaceOrAppend(classes: List<SchoolClass>, schoolClass: SchoolClass): List<SchoolClass> =
        if (classes.any { it.id == schoolClass.id }) {
            classes.map { if (it.id == schoolClass.id) schoolClass else it }
        } else {
            classes + schoolClass
        }
}
