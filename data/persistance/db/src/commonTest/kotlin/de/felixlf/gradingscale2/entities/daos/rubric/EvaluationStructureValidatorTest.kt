package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EvaluationStructureValidatorTest {

    private fun evaluation(id: String = "ev-1", classId: String = "class-1") =
        Evaluation(id = id, rubricId = "r-1", name = "Exam", classId = classId)

    @Test
    fun accepts_non_blank_id_and_class_regardless_of_the_ignored_roster() {
        assertTrue(EvaluationStructureValidator.isValid(evaluation()))
        // The roster is a read model joined from the class, so even duplicates in it do not matter on write.
        val duplicateRoster = persistentListOf(RosterStudent(Student("s1", "A")), RosterStudent(Student("s1", "A")))
        assertTrue(EvaluationStructureValidator.isValid(evaluation().copy(students = duplicateRoster)))
    }

    @Test
    fun rejects_blank_class_id() {
        assertFalse(EvaluationStructureValidator.isValid(evaluation(classId = "")))
        assertFalse(EvaluationStructureValidator.isValid(evaluation(classId = "   ")))
    }

    @Test
    fun rejects_blank_evaluation_id() {
        assertFalse(EvaluationStructureValidator.isValid(evaluation(id = "")))
        assertFalse(EvaluationStructureValidator.isValid(evaluation(id = " ")))
    }
}
