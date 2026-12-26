package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Fixture: distractor class Other (Zoe) with e0, then 9b (Lena, Anna) with e1 and e2; Lena is graded in e1. */
class ClassMemberUseCasesTest {

    private val other = schoolClass("class-other", "Other", zoe)
    private val nineB = schoolClass("class-9b", "9b", lena, anna)

    private fun ClassesTestHarness.seed() {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(zoe, lena, anna, mia, jonas),
            classes = persistentListOf(other, nineB),
            evaluations = persistentListOf(
                evaluation("e0", other.id, RosterStudent(zoe)),
                evaluation("e1", nineB.id, RosterStudent(lena), RosterStudent(anna)),
                evaluation("e2", nineB.id, RosterStudent(lena), RosterStudent(anna)),
            ),
            grades = persistentListOf(grade("e1", lena)),
        )
    }

    private val notMember = RemoveClassMemberError.NotMember.left()
    private val failed = RemoveClassMemberError.Failed.left()

    private fun TestScope.seeded() = ClassesTestHarness(this).apply { seed() }

    private fun ClassesTestHarness.rosterIds(evaluationId: String) = storedEvaluation(evaluationId).students.map { it.student.id }

    @Test
    fun add_members_ids_and_names_is_one_atomic_write() = runTest {
        val harness = seeded()

        val added = harness.addMembers(nineB.id, listOf(mia.id, anna.id, mia.id), listOf(" Nina ", "", "  ", "Nina")).getOrNull()!!

        assertEquals(listOf("upsertClass"), harness.state.writes)
        val nina1 = Student("gen-1", "Nina")
        val nina2 = Student("gen-2", "Nina")
        assertEquals(AddedClassMembers(nineB.id, persistentListOf("mia", "gen-1", "gen-2"), persistentListOf(nina1, nina2)), added)
        assertEquals(3, added.count)
        assertEquals(listOf("lena", "anna", "mia", "gen-1", "gen-2"), harness.memberIds(nineB.id))
        assertEquals(listOf("lena", "anna", "mia", "gen-1", "gen-2"), harness.rosterIds("e1"))
        assertEquals(listOf("lena", "anna", "mia", "gen-1", "gen-2"), harness.rosterIds("e2"))
        assertEquals(listOf("zoe"), harness.rosterIds("e0"))
        assertEquals(nina2, harness.state.snapshot.value.students.last())
    }

    @Test
    fun add_nothing_new_writes_nothing() = runTest {
        val harness = seeded()

        assertEquals(
            Some(AddedClassMembers(nineB.id, persistentListOf(), persistentListOf())),
            harness.addMembers(nineB.id, listOf(lena.id), emptyList()),
        )
        assertEquals(Some(0), harness.addMembers(nineB.id, emptyList(), listOf(" ")).map { it.count })
        assertTrue(harness.state.writes.isEmpty())
        assertEquals(0, harness.generatedIds)
    }

    @Test
    fun add_unknown_student_or_class_writes_nothing() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value

        assertEquals(None, harness.addMembers(nineB.id, listOf("ghost"), listOf("Nina")))
        assertEquals(None, harness.addMembers("missing", listOf(mia.id), emptyList()))

        assertEquals(before, harness.state.snapshot.value)
        assertEquals(listOf("upsertClass"), harness.state.writes, "the unknown class is never written")
    }

    @Test
    fun undo_add_removes_memberships_and_deletes_created_students() = runTest {
        val harness = seeded()
        val added = harness.addMembers(nineB.id, listOf(mia.id), listOf("Nina")).getOrNull()!!

        assertEquals(Some(Unit), harness.undoAdd(added))

        assertEquals(listOf("lena", "anna"), harness.memberIds(nineB.id))
        assertEquals(listOf("lena", "anna"), harness.rosterIds("e1"))
        assertEquals(listOf(zoe, lena, anna, mia, jonas), harness.state.snapshot.value.students, "Mia stays, Nina is gone")
        assertEquals(listOf("upsertClass", "upsertClass", "deleteStudent"), harness.state.writes)
    }

    @Test
    fun undo_add_deletes_nothing_when_the_membership_write_fails() = runTest {
        val harness = seeded()
        val added = harness.addMembers(nineB.id, listOf(mia.id), listOf("Nina")).getOrNull()!!
        harness.state.shouldFail = true

        assertEquals(None, harness.undoAdd(added))

        assertEquals(listOf("lena", "anna", "mia", "gen-1"), harness.memberIds(nineB.id))
        assertEquals("Nina", harness.state.snapshot.value.students.last().name)
        assertFalse("deleteStudent" in harness.state.writes)
    }

    @Test
    fun remove_member_keeps_graded_rows_and_restore_brings_it_back() = runTest {
        val harness = seeded()

        val removed = harness.removeMember(nineB.id, lena.id).getOrNull()!!

        assertEquals(RemovedClassMember(nineB.id, lena), removed)
        assertEquals(listOf("anna"), harness.memberIds(nineB.id))
        assertEquals(listOf(RosterStudent(lena, leftClass = true), RosterStudent(anna)), harness.storedEvaluation("e1").students)
        assertEquals(listOf("anna"), harness.rosterIds("e2"))
        assertEquals(listOf(grade("e1", lena)), harness.state.snapshot.value.grades)

        assertEquals(Some(Unit), harness.restoreMember(removed))

        assertEquals(listOf("anna", "lena"), harness.memberIds(nineB.id))
        assertEquals(listOf(RosterStudent(lena), RosterStudent(anna)), harness.storedEvaluation("e1").students)
        assertEquals(listOf("anna", "lena"), harness.rosterIds("e2"))
        assertEquals(listOf(grade("e1", lena)), harness.state.snapshot.value.grades)
    }

    @Test
    fun remove_non_member_and_restore_existing_member_write_nothing() = runTest {
        val harness = seeded()

        assertEquals(notMember, harness.removeMember(nineB.id, zoe.id))
        assertEquals(notMember, harness.removeMember(nineB.id, "ghost"))
        assertEquals(notMember, harness.removeMember("missing", lena.id))
        assertEquals(Some(Unit), harness.restoreMember(RemovedClassMember(nineB.id, anna)))

        assertTrue(harness.state.writes.isEmpty())
    }

    @Test
    fun remove_member_whose_student_is_not_stored_is_NotMember() = runTest {
        val harness = seeded()
        harness.state.snapshot.update { it.copy(students = persistentListOf(zoe, anna)) }

        assertEquals(notMember, harness.removeMember(nineB.id, lena.id))

        assertTrue(harness.state.writes.isEmpty())
    }

    @Test
    fun remove_member_removed_meanwhile_is_NotMember_and_written_once() = runTest {
        val harness = seeded()
        harness.classDao.holdNextWrite()

        val first = async { harness.removeMember(nineB.id, lena.id) }
        val second = async { harness.removeMember(nineB.id, lena.id) }
        runCurrent()
        harness.classDao.release()

        assertEquals(RemovedClassMember(nineB.id, lena).right(), first.await())
        assertEquals(notMember, second.await())
        assertEquals(listOf("anna"), harness.memberIds(nineB.id))
        assertEquals(listOf("upsertClass"), harness.state.writes)
    }

    @Test
    fun remove_member_refused_write_is_Failed() = runTest {
        val harness = seeded()
        harness.state.shouldFail = true

        assertEquals(failed, harness.removeMember(nineB.id, lena.id))

        assertEquals(listOf("lena", "anna"), harness.memberIds(nineB.id))
    }

    @Test
    fun remove_member_class_read_that_never_answers_is_Failed() = runTest {
        val harness = seeded()
        harness.classDao.readsHang = true

        assertEquals(failed, harness.removeMember(nineB.id, lena.id))

        assertEquals(listOf("lena", "anna"), harness.memberIds(nineB.id))
        assertTrue(harness.state.writes.isEmpty())
    }

    @Test
    fun restore_member_of_a_deleted_student_is_None() = runTest {
        val harness = seeded()
        val removed = harness.removeMember(nineB.id, anna.id).getOrNull()!!
        assertTrue(harness.deleteStudent(anna.id, confirmedGradedEvaluations = 0).isRight())

        assertEquals(None, harness.restoreMember(removed))

        assertEquals(listOf("lena"), harness.memberIds(nineB.id))
    }

    @Test
    fun remove_member_student_read_that_never_answers_is_Failed_after_the_cap() = runTest {
        val harness = ClassesTestHarness(
            this,
            wrapStudents = { real ->
                object : StudentRepository by real {
                    override fun getStudentById(id: String): Flow<Student?> = flow { awaitCancellation() }
                }
            },
        ).apply { seed() }

        val result = async { harness.removeMember(nineB.id, lena.id) }
        advanceTimeBy(ReadCap.TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        runCurrent()

        assertEquals(failed, result.await())
        assertEquals(listOf("lena", "anna"), harness.memberIds(nineB.id))
        assertTrue(harness.state.writes.isEmpty())
    }
}
