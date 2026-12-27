package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeSchoolClassDao(
    private val state: FakeRubricStateHolder,
) : SchoolClassDao {
    override fun getAllClasses(): Flow<ImmutableList<SchoolClass>> = state.snapshot.map { it.classes }.distinctUntilChanged()

    override fun getClassById(id: String): Flow<SchoolClass?> =
        state.snapshot.map { snap -> snap.classes.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> = option {
        state.writes += "upsertClass"
        ensure(!state.shouldFail)
        val snap = state.snapshot.value
        val known = snap.students.map { it.id }.toSet()
        ensure(newStudents.none { it.id in known })
        ensure(schoolClass.studentIds.all { it in known || newStudents.any { student -> student.id == it } })
        state.snapshot.value = apply(snap, schoolClass, newStudents)
    }

    override suspend fun restoreClass(schoolClass: SchoolClass): Option<Unit> = option {
        val snap = state.snapshot.value
        ensure(snap.classes.none { it.id == schoolClass.id })
        val known = snap.students.map { it.id }.toSet()
        val remaining = schoolClass.copy(studentIds = schoolClass.studentIds.removeAll { it !in known })
        ensure(write("restoreClass") { apply(snap, remaining, emptyList()) })
    }

    override suspend fun deleteClass(classId: String): Option<Unit> = option {
        state.writes += "deleteClass"
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.evaluations.none { it.classId == classId })
        state.snapshot.update { current -> current.copy(classes = current.classes.filterNot { it.id == classId }.toImmutableList()) }
    }

    override suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): Option<ImmutableList<String>> = option {
        val snap = state.snapshot.value
        val stored = ensureNotNull(snap.classes.firstOrNull { it.id == classId })
        val known = snap.students.map { it.id }.toSet()
        val newIds = newStudents.map { it.id }
        ensure(studentIds.none(String::isBlank) && studentIds.toSet().size == studentIds.size)
        ensure(newIds.toSet().size == newIds.size && studentIds.containsAll(newIds) && newIds.none { it in known })
        ensure(studentIds.all { it in known || it in newIds })
        val addedIds = studentIds.filterNot { it in stored.studentIds }
        if (addedIds.isNotEmpty()) {
            val changed = stored.copy(studentIds = stored.studentIds.addingAll(addedIds))
            ensure(write("addMembers") { apply(snap, changed, newStudents) })
        }
        addedIds.toImmutableList()
    }

    override suspend fun removeMembers(classId: String, studentIds: Collection<String>): Option<ImmutableList<String>> = option {
        val snap = state.snapshot.value
        val stored = ensureNotNull(snap.classes.firstOrNull { it.id == classId })
        val removedIds = stored.studentIds.filter { it in studentIds }
        if (removedIds.isNotEmpty()) {
            val changed = stored.copy(studentIds = stored.studentIds.removingAll(removedIds))
            ensure(write("removeMembers") { apply(snap, changed, emptyList()) })
        }
        removedIds.toImmutableList()
    }

    override suspend fun renameClass(classId: String, name: String): Option<Unit> =
        updateDetails("renameClass", classId) { it.copy(name = name) }

    override suspend fun setClassArchived(classId: String, archived: Boolean): Option<Unit> =
        updateDetails("setClassArchived", classId) { it.copy(archived = archived) }

    private fun updateDetails(command: String, classId: String, change: (SchoolClass) -> SchoolClass): Option<Unit> = option {
        val snap = state.snapshot.value
        val stored = ensureNotNull(snap.classes.firstOrNull { it.id == classId })
        val changed = change(stored)
        if (changed != stored) ensure(write(command) { apply(snap, changed, emptyList()) })
    }

    /** False when the store refuses; [FakeRubricStateHolder.writes] then still names the attempt. */
    private fun write(command: String, next: () -> FakeRubricSnapshot): Boolean {
        state.writes += command
        if (state.shouldFail) return false
        state.snapshot.value = next()
        return true
    }

    private fun apply(snap: FakeRubricSnapshot, schoolClass: SchoolClass, newStudents: Collection<Student>): FakeRubricSnapshot {
        val storedIds = snap.classes.firstOrNull { it.id == schoolClass.id }?.studentIds.orEmpty()
        val classes = if (snap.classes.none { it.id == schoolClass.id }) {
            snap.classes + schoolClass
        } else {
            snap.classes.map { if (it.id == schoolClass.id) schoolClass else it }
        }
        val withClass = snap.copy(students = (snap.students + newStudents).toImmutableList(), classes = classes.toImmutableList())
        return FakeClassRoster.sync(
            snapshot = withClass,
            classId = schoolClass.id,
            added = schoolClass.studentIds - storedIds.toSet(),
            removed = storedIds - schoolClass.studentIds.toSet(),
        )
    }
}
