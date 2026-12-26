package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Pure delete / restore transforms. Fixture: Ben is the distractor listed first everywhere; Anna is a member of 9b
 * (e1) and left 9c (e3) with a grade there.
 */
class StudentStoreMutationsTest {

    private val ben = Student("ben", "Ben")
    private val anna = Student("anna", "Anna")
    private val rubric =
        Rubric("r1", "Oral", gradeScaleId = "de", criteria = persistentListOf(Criterion("c1", "One", 0.5), Criterion("c2", "Two", 0.5)))

    private fun grade(evaluationId: String, studentId: String, criterionId: String) = CriterionGrade(
        evaluationId,
        studentId,
        criterionId,
        "level",
    )

    private val data = RubricStoreData(
        rubrics = persistentListOf(rubric),
        students = persistentListOf(ben, anna),
        classes = persistentListOf(
            SchoolClass("class-9c", "9c", studentIds = persistentListOf("ben")),
            SchoolClass("class-9b", "9b", studentIds = persistentListOf("ben", "anna")),
        ),
        evaluations = persistentListOf(
            StoredEvaluation(
                "e3",
                "r1",
                "E3",
                "class-9c",
                persistentListOf(StoredRosterEntry("ben"), StoredRosterEntry("anna", leftClass = true)),
            ),
            StoredEvaluation("e1", "r1", "E1", "class-9b", persistentListOf(StoredRosterEntry("ben"), StoredRosterEntry("anna"))),
        ),
        criterionGrades = persistentListOf(
            grade("e3", "ben", "c1"),
            grade("e3", "anna", "c2"),
            grade("e1", "anna", "c2"),
            grade("e1", "anna", "c1"),
        ),
    )

    private val snapshot = DeletedStudent(
        student = anna,
        classIds = persistentListOf("class-9b"),
        rosterEntries = persistentListOf(DeletedRosterEntry("e3", leftClass = true), DeletedRosterEntry("e1", leftClass = false)),
        grades = persistentListOf(grade("e1", "anna", "c1"), grade("e1", "anna", "c2"), grade("e3", "anna", "c2")),
    )

    @Test
    fun delete_returns_the_snapshot_sorted_like_sql_and_removes_everything() {
        val update = assertNotNull(StudentStoreMutations.deleteStudent(data, "anna").getOrNull())

        assertEquals(snapshot, update.result)
        assertEquals(listOf(ben), update.data.students)
        assertEquals(listOf(listOf("ben"), listOf("ben")), update.data.classes.map { it.studentIds })
        assertEquals(listOf(listOf(StoredRosterEntry("ben")), listOf(StoredRosterEntry("ben"))), update.data.evaluations.map { it.roster })
        assertEquals(listOf(grade("e3", "ben", "c1")), update.data.criterionGrades)
        assertEquals(None, StudentStoreMutations.deleteStudent(data, "missing"))
    }

    @Test
    fun restore_appends_rows_and_memberships_and_re_inserts_grades() {
        val deleted = assertNotNull(StudentStoreMutations.deleteStudent(data, "anna").getOrNull())

        val restored = assertNotNull(StudentRestoreStoreMutations.restoreStudent(deleted.data, deleted.result).getOrNull())

        assertEquals(listOf(ben, anna), restored.students)
        assertEquals(listOf(listOf("ben"), listOf("ben", "anna")), restored.classes.map { it.studentIds })
        assertEquals(
            listOf(
                listOf(StoredRosterEntry("ben"), StoredRosterEntry("anna", leftClass = true)),
                listOf(StoredRosterEntry("ben"), StoredRosterEntry("anna")),
            ),
            restored.evaluations.map { it.roster },
        )
        assertEquals(data.criterionGrades.toSet(), restored.criterionGrades.toSet())
        assertEquals(None, StudentRestoreStoreMutations.restoreStudent(restored, deleted.result), "the id exists again")
    }

    @Test
    fun restore_drops_invalid_grades_and_ungraded_leaver_rows_and_skips_missing_parts() {
        val deleted = assertNotNull(StudentStoreMutations.deleteStudent(data, "anna").getOrNull())
        val onlyC1 = rubric.copy(criteria = persistentListOf(Criterion("c1", "One", 1.0)))
        val changed = deleted.data.copy(
            rubrics = persistentListOf(onlyC1),
            evaluations = deleted.data.evaluations.add(
                StoredEvaluation("e9", "r1", "New", "class-9b", persistentListOf(StoredRosterEntry("ben"))),
            ),
        )
        val withMissing = deleted.result.copy(
            classIds = persistentListOf("class-gone", "class-9b"),
            rosterEntries = (deleted.result.rosterEntries + DeletedRosterEntry("e-gone", leftClass = true)).toImmutableList(),
        )

        val restored = assertNotNull(StudentRestoreStoreMutations.restoreStudent(changed, withMissing).getOrNull())

        assertEquals(listOf(StoredRosterEntry("ben")), restored.evaluations[0].roster, "its only grade was on c2")
        assertEquals(listOf(StoredRosterEntry("ben"), StoredRosterEntry("anna")), restored.evaluations[1].roster)
        assertEquals(
            listOf(StoredRosterEntry("ben"), StoredRosterEntry("anna")),
            restored.evaluations[2].roster,
            "Not started in a new evaluation",
        )
        assertEquals(listOf(grade("e3", "ben", "c1"), grade("e1", "anna", "c1")), restored.criterionGrades)
        assertEquals(listOf("class-9c", "class-9b"), restored.classes.map { it.id })
    }

    /** The criteria of a damaged rubric cannot be read, so its grades go back as they were instead of being checked. */
    @Test
    fun restore_brings_back_the_grades_of_a_damaged_rubric() {
        val damaged = data.copy(
            rubrics = persistentListOf(),
            damagedRubrics = persistentListOf(Json.parseToJsonElement("""{"id":"r1","name":"Oral"}""")),
        )
        val deleted = assertNotNull(StudentStoreMutations.deleteStudent(damaged, "anna").getOrNull())

        val restored = assertNotNull(StudentRestoreStoreMutations.restoreStudent(deleted.data, deleted.result).getOrNull())

        assertEquals(damaged.criterionGrades.toSet(), restored.criterionGrades.toSet())
        assertEquals(damaged.evaluations, restored.evaluations)
        assertEquals(damaged.damagedRubrics, restored.damagedRubrics)
        assertEquals(None, CriterionGradeStoreMutations.upsertGrade(restored, grade("e1", "anna", "c1")), "grading stays refused")
    }

    @Test
    fun restore_drops_grades_of_a_missing_rubric_although_another_one_is_damaged() {
        val missing = data.copy(
            rubrics = persistentListOf(),
            damagedRubrics = persistentListOf(Json.parseToJsonElement("""{"id":"other"}""")),
        )
        val deleted = assertNotNull(StudentStoreMutations.deleteStudent(missing, "anna").getOrNull())

        val restored = assertNotNull(StudentRestoreStoreMutations.restoreStudent(deleted.data, deleted.result).getOrNull())

        assertEquals(listOf(grade("e3", "ben", "c1")), restored.criterionGrades)
    }

    /** As in SQL, a grade needs its student on the roster, also when the criteria cannot be checked. */
    @Test
    fun restore_does_not_bring_back_a_damaged_rubric_grade_without_a_roster_row() {
        val damaged = data.copy(
            rubrics = persistentListOf(),
            damagedRubrics = persistentListOf(Json.parseToJsonElement("""{"id":"r1"}""")),
        )
        val deleted = assertNotNull(StudentStoreMutations.deleteStudent(damaged, "anna").getOrNull())
        val withoutRosterRow = deleted.result.copy(rosterEntries = persistentListOf())

        val restored = assertNotNull(StudentRestoreStoreMutations.restoreStudent(deleted.data, withoutRosterRow).getOrNull())

        assertEquals(
            listOf(grade("e3", "ben", "c1"), grade("e1", "anna", "c1"), grade("e1", "anna", "c2")),
            restored.criterionGrades,
            "e1 gets a row again through the class, e3 does not",
        )
    }
}
