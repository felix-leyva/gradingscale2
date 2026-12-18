package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EvaluationStructureValidatorTest {

    private fun evaluation(vararg studentIds: String) = Evaluation(
        id = "ev-1",
        rubricId = "r-1",
        name = "Exam",
        students = studentIds.map { Student(id = it, name = "Name $it") }.toPersistentList(),
    )

    @Test
    fun accepts_unique_students_and_no_students() {
        assertTrue(EvaluationStructureValidator.isValid(evaluation()))
        assertTrue(EvaluationStructureValidator.isValid(evaluation("st-1")))
        assertTrue(EvaluationStructureValidator.isValid(evaluation("st-1", "st-2", "st-3")))
    }

    @Test
    fun rejects_blank_student_id_after_valid_ones() {
        assertFalse(EvaluationStructureValidator.isValid(evaluation("st-1", "")))
        assertFalse(EvaluationStructureValidator.isValid(evaluation("st-1", "   ")))
    }

    @Test
    fun rejects_duplicate_student_ids_even_when_not_adjacent() {
        assertFalse(EvaluationStructureValidator.isValid(evaluation("st-1", "st-2", "st-1")))
    }
}
