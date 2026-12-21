package de.felixlf.gradingscale2.entities.repositories

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SchoolClassRepositoryTest {

    private val state = FakeRubricStateHolder()
    private val dao = GatedSchoolClassDao(FakeSchoolClassDao(state))
    private val sut = SchoolClassRepositoryImpl(dao)

    private val anna = Student("anna", "Anna")
    private val ben = Student("ben", "Ben")
    private val nineB = SchoolClass("class-9b", "9b", studentIds = persistentListOf("anna"))
    private val other = SchoolClass("class-other", "Other", studentIds = persistentListOf("anna"))

    private fun seed() {
        state.snapshot.value = FakeRubricSnapshot(students = persistentListOf(anna, ben), classes = persistentListOf(other, nineB))
    }

    @Test
    fun update_class_serialises_concurrent_writes() = runTest {
        seed()
        dao.holdNextWrite()

        val rename = async { sut.updateClass(nineB.id, emptyList()) { it.copy(name = "10b") } }
        runCurrent()
        val add = async { sut.updateClass(nineB.id, emptyList()) { it.copy(studentIds = it.studentIds.add("ben")) } }
        runCurrent()
        assertFalse(add.isCompleted)
        assertTrue(state.writes.isEmpty(), "the rename is held inside its write, the add waits for the lock")

        dao.release()

        assertEquals(Some(ClassUpdate(nineB, nineB.copy(name = "10b"))), rename.await())
        assertEquals(
            Some(ClassUpdate(nineB.copy(name = "10b"), nineB.copy(name = "10b", studentIds = persistentListOf("anna", "ben")))),
            add.await(),
        )
        assertEquals(nineB.copy(name = "10b", studentIds = persistentListOf("anna", "ben")), state.snapshot.value.classes.last())
        assertEquals(other, state.snapshot.value.classes.first())
    }

    @Test
    fun update_class_without_change_writes_nothing_and_unknown_is_None() = runTest {
        seed()

        assertEquals(Some(ClassUpdate(nineB, nineB)), sut.updateClass(nineB.id, emptyList()) { it })
        assertEquals(None, sut.updateClass("missing", emptyList()) { it.copy(name = "X") })
        assertTrue(state.writes.isEmpty())

        state.shouldFail = true
        assertEquals(None, sut.updateClass(nineB.id, emptyList()) { it.copy(name = "X") })
        assertEquals(nineB, state.snapshot.value.classes.last())
    }

    @Test
    fun update_class_passes_new_students_to_the_same_write() = runTest {
        seed()
        val cem = Student("cem", "Cem")

        assertTrue(sut.updateClass(nineB.id, listOf(cem)) { it.copy(studentIds = it.studentIds.add("cem")) }.isSome())

        assertEquals(listOf(anna, ben, cem), state.snapshot.value.students)
        assertEquals(listOf("upsertClass"), state.writes)
    }

    @Test
    fun read_that_never_answers_is_None_after_the_cap() = runTest {
        seed()
        dao.readsHang = true

        val update = async { sut.updateClass(nineB.id, emptyList()) { it.copy(name = "X") } }
        val delete = async { sut.deleteClass(nineB.id) }
        advanceTimeBy(ReadCap.TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(update.isCompleted)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(None, update.await())
        advanceTimeBy(ReadCap.TIMEOUT_MILLIS + 1)
        runCurrent()
        assertEquals(None, delete.await())
        assertTrue(state.writes.isEmpty())
    }

    @Test
    fun delete_class_returns_the_stored_class() = runTest {
        seed()
        state.snapshot.value = state.snapshot.value.copy(
            rubrics = persistentListOf(Rubric("r1", "R", gradeScaleId = "de", criteria = persistentListOf())),
            evaluations = persistentListOf(Evaluation("e1", "r1", "E", classId = other.id)),
        )

        assertEquals(Some(nineB), sut.deleteClass(nineB.id))
        assertEquals(None, sut.deleteClass(nineB.id))
        assertEquals(None, sut.deleteClass(other.id), "refused while used")
        assertEquals(listOf(other), state.snapshot.value.classes)
    }

    @Test
    fun upsert_class_takes_the_lock() = runTest {
        seed()
        dao.holdNextWrite()
        val rename = async { sut.updateClass(nineB.id, emptyList()) { it.copy(name = "10b") } }
        runCurrent()
        val upsert = async { sut.upsertClass(SchoolClass("class-new", "New"), emptyList()) }
        runCurrent()
        assertFalse(upsert.isCompleted)

        dao.release()

        assertEquals(Some(Unit), upsert.await())
        assertTrue(rename.await().isSome())
        assertEquals(listOf("class-other", "class-9b", "class-new"), state.snapshot.value.classes.map { it.id })
    }
}
