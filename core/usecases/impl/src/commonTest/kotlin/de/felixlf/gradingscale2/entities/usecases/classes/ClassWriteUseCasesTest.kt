package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassWriteUseCasesTest {

    private val nineB = schoolClass("class-9b", "9b", lena, anna)
    private val eightA = schoolClass("class-8a", "8a", mia, anna, archived = true)

    private fun TestScope.seeded(): ClassesTestHarness = ClassesTestHarness(this).apply {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(lena, anna, mia),
            classes = persistentListOf(nineB, eightA),
            evaluations = persistentListOf(evaluation("e1", nineB.id, RosterStudent(lena), RosterStudent(anna))),
            grades = persistentListOf(grade("e1", lena)),
        )
    }

    @Test
    fun create_class_empty_trims_the_name() = runTest {
        val harness = seeded()

        assertEquals(Some("gen-1"), harness.createClass(" 10b ", copyMembersFromClassId = null))

        assertEquals(SchoolClass("gen-1", "10b"), harness.schoolClass("gen-1"))
        assertEquals(listOf("upsertClass"), harness.state.writes)
    }

    @Test
    fun create_class_copies_members_of_an_archived_class_as_active() = runTest {
        val harness = seeded()
        val studentsBefore = harness.state.snapshot.value.students

        assertEquals(Some("gen-1"), harness.createClass("8a 2026/27", copyMembersFromClassId = eightA.id))

        assertEquals(
            SchoolClass("gen-1", "8a 2026/27", archived = false, studentIds = persistentListOf("mia", "anna")),
            harness.schoolClass("gen-1"),
        )
        assertEquals(studentsBefore, harness.state.snapshot.value.students, "links ids, never duplicates students")
        assertEquals(eightA, harness.schoolClass(eightA.id))
    }

    @Test
    fun create_class_fails_without_writing_for_a_missing_source_or_a_failed_write() = runTest {
        val harness = seeded()
        assertEquals(None, harness.createClass("Copy", copyMembersFromClassId = "missing"))
        assertTrue(harness.state.writes.isEmpty())

        harness.state.shouldFail = true
        assertEquals(None, harness.createClass("New", copyMembersFromClassId = null))
        assertNull(harness.schoolClass("gen-2"))
    }

    @Test
    fun rename_stores_as_typed_and_skips_unchanged() = runTest {
        val harness = seeded()
        val evaluationsBefore = harness.state.snapshot.value.evaluations

        assertEquals(Some(Unit), harness.renameClass(nineB.id, "10b "))
        assertEquals(nineB.copy(name = "10b "), harness.schoolClass(nineB.id))
        assertEquals(listOf("upsertClass"), harness.state.writes)

        assertEquals(Some(Unit), harness.renameClass(nineB.id, "10b "))
        assertEquals(listOf("upsertClass"), harness.state.writes, "unchanged → no write")
        assertEquals(evaluationsBefore, harness.state.snapshot.value.evaluations)
        assertEquals("10b ", harness.storedEvaluation("e1").className)
        assertEquals(None, harness.renameClass("missing", "X"))
    }

    @Test
    fun archive_and_restore_keep_evaluations_and_grades() = runTest {
        val harness = seeded()
        val before = harness.state.snapshot.value

        assertEquals(Some(Unit), harness.setArchived(nineB.id, archived = true))
        assertEquals(nineB.copy(archived = true), harness.schoolClass(nineB.id))
        assertEquals(before.evaluations, harness.state.snapshot.value.evaluations)
        assertEquals(before.grades, harness.state.snapshot.value.grades)

        assertEquals(Some(Unit), harness.setArchived(nineB.id, archived = false))
        assertEquals(nineB, harness.schoolClass(nineB.id))
        assertEquals(Some(Unit), harness.setArchived(nineB.id, archived = false))
        assertEquals(2, harness.state.writes.size, "unchanged → no write")
        assertEquals(None, harness.setArchived("missing", archived = true))

        harness.state.shouldFail = true
        assertEquals(None, harness.setArchived(nineB.id, archived = true))
        assertEquals(nineB, harness.schoolClass(nineB.id))
    }
}
