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

    override suspend fun deleteClass(classId: String): Option<Unit> = option {
        state.writes += "deleteClass"
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.evaluations.none { it.classId == classId })
        state.snapshot.update { current -> current.copy(classes = current.classes.filterNot { it.id == classId }.toImmutableList()) }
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
