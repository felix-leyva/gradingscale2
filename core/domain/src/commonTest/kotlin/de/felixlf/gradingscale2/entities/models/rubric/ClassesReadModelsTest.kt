package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ClassesReadModelsTest {

    @Test
    fun other_active_classes() {
        val archived = ClassRef("old", "8b", archived = true)
        val open = ClassRef("open", "9b", archived = false)
        val club = ClassRef("club", "Club", archived = false)
        val nineA = ClassRef("9a", "9a", archived = false)
        val student = StudentWithClasses(Student("s1", "Anna"), persistentListOf(archived, club, open, nineA))

        assertEquals(listOf(club, nineA), student.otherActiveClasses("open"))
        assertEquals(listOf(club, open, nineA), student.otherActiveClasses("unknown"))
        assertEquals(emptyList(), StudentWithClasses(Student("s2", "Ben"), persistentListOf(archived)).otherActiveClasses("open"))
    }

    @Test
    fun deleted_student_counts_distinct_graded_evaluations() {
        fun grade(evaluationId: String, criterionId: String) = CriterionGrade(evaluationId, "s1", criterionId, "level")
        val deleted = DeletedStudent(
            student = Student("s1", "Anna"),
            classIds = persistentListOf("c1"),
            rosterEntries = persistentListOf(
                DeletedRosterEntry("e1", false),
                DeletedRosterEntry("e2", true),
                DeletedRosterEntry("e3", false),
            ),
            grades = persistentListOf(grade("e1", "a"), grade("e1", "b"), grade("e2", "a")),
        )

        assertEquals(2, deleted.gradedEvaluationCount)
        assertEquals(0, deleted.copy(grades = persistentListOf()).gradedEvaluationCount)
    }
}
