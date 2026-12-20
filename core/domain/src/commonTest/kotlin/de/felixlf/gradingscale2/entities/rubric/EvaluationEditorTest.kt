package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class EvaluationEditorTest {

    private val anna = Student(id = "s1", name = "Anna Becker")
    private val jonas = Student(id = "s2", name = "Jonas Weber")
    private val lena = Student(id = "s3", name = "Lena Hoffmann")
    private val evaluation = Evaluation(
        id = "e1",
        rubricId = "r1",
        name = "Spanish oral exam",
        groupName = "9b",
        students = persistentListOf(anna, jonas, lena),
    )

    private var generated = 0
    private val countingGenerator: () -> String = { "s-${++generated}" }

    private fun apply(edit: EvaluationEdit, base: Evaluation = evaluation) = EvaluationEditor.apply(base, edit, countingGenerator)

    @Test
    fun apply_rename_trims_and_keepsBlank() {
        val renamed = apply(EvaluationEdit.Rename(name = "  Spanish oral exam 2 ", groupName = " 9c\t"))
        assertEquals("Spanish oral exam 2", renamed.name)
        assertEquals("9c", renamed.groupName)
        assertEquals(evaluation.students, renamed.students)
        assertEquals(evaluation.rubricId, renamed.rubricId)
        assertEquals(evaluation.id, renamed.id)

        val blank = apply(EvaluationEdit.Rename(name = "   ", groupName = ""))
        assertEquals("", blank.name)
        assertEquals("", blank.groupName)
        assertEquals(0, generated)
    }

    @Test
    fun apply_addStudents_appendsInOrderWithFreshIds() {
        val base = evaluation.copy(students = persistentListOf(anna, jonas))
        val added = apply(EvaluationEdit.AddStudents(persistentListOf("Paul Schneider", "Mia Koch", "Anna Becker")), base)
        assertEquals(
            listOf(anna, jonas, Student("s-1", "Paul Schneider"), Student("s-2", "Mia Koch"), Student("s-3", "Anna Becker")),
            added.students,
        )
        assertEquals(3, generated)

        val unchanged = apply(EvaluationEdit.AddStudents(persistentListOf()), base)
        assertEquals(base, unchanged)
        assertEquals(3, generated)
    }

    @Test
    fun apply_renameAndRemove_targetOnlyTheMatchingId() {
        val twin = Student(id = "s4", name = "Jonas Weber")
        val base = evaluation.copy(students = persistentListOf(anna, twin, jonas, lena))

        val renamed = apply(EvaluationEdit.RenameStudent(studentId = "s2", name = "  Jonas Weber-Klein "), base)
        assertEquals(listOf(anna, twin, Student("s2", "Jonas Weber-Klein"), lena), renamed.students)

        val blankName = apply(EvaluationEdit.RenameStudent(studentId = "s2", name = "  "), base)
        assertEquals(listOf(anna, twin, Student("s2", ""), lena), blankName.students)

        assertEquals(base, apply(EvaluationEdit.RenameStudent(studentId = "gone", name = "X"), base))

        val removed = apply(EvaluationEdit.RemoveStudent(studentId = "s2"), base)
        assertEquals(listOf(anna, twin, lena), removed.students)
        assertEquals(base, apply(EvaluationEdit.RemoveStudent(studentId = "gone"), base))
        assertEquals(0, generated)
    }

    @Test
    fun apply_restoreStudent_clampsIndexAndIsIdempotent() {
        val paul = Student(id = "s9", name = "Paul Schneider")
        fun restoredAt(index: Int) = apply(EvaluationEdit.RestoreStudent(paul, index)).students

        assertEquals(listOf(paul, anna, jonas, lena), restoredAt(0))
        assertEquals(listOf(anna, paul, jonas, lena), restoredAt(1))
        assertEquals(listOf(anna, jonas, lena, paul), restoredAt(3))
        assertEquals(listOf(anna, jonas, lena, paul), restoredAt(8))
        assertEquals(listOf(paul, anna, jonas, lena), restoredAt(-1))
        val empty = evaluation.copy(students = persistentListOf())
        assertEquals(listOf(paul), apply(EvaluationEdit.RestoreStudent(paul, 2), empty).students)

        val alreadyThere = EvaluationEdit.RestoreStudent(jonas.copy(name = "Other name"), 0)
        assertSame(evaluation, apply(alreadyThere))

        val removed = apply(EvaluationEdit.RemoveStudent(jonas.id))
        val restored = apply(EvaluationEdit.RestoreStudent(jonas, 1), removed)
        assertEquals(evaluation, restored)
    }
}
