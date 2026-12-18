package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.SelectAllEvaluationsWithStudents
import de.felixlf.gradingscale2.SelectEvaluationByIdWithStudents
import de.felixlf.gradingscale2.SelectEvaluationsByRubricIdWithStudents
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluationDbMapperTest {

    private val sut = EvaluationDbMapper()

    @Test
    fun empty_rows_return_empty_list_or_null() {
        assertTrue(sut.fromAllEvaluationRows(emptyList()).isEmpty())
        assertTrue(sut.fromRubricEvaluationRows(emptyList()).isEmpty())
        assertNull(sut.fromEvaluationByIdRows(emptyList()))
    }

    @Test
    fun fromEvaluationByIdRows_sorts_students_by_position_handles_null_position_and_filters_partial_nulls() {
        val rows = listOf(
            SelectEvaluationByIdWithStudents("ev-1", "r-1", "Oral", "9b", "st-null-pos", "Zoe", null),
            SelectEvaluationByIdWithStudents("ev-1", "r-1", "Oral", "9b", "st-2", "Jonas", 2L),
            SelectEvaluationByIdWithStudents("ev-1", "r-1", "Oral", "9b", null, "MissingId", 0L),
            SelectEvaluationByIdWithStudents("ev-1", "r-1", "Oral", "9b", "st-missing-name", null, 0L),
            SelectEvaluationByIdWithStudents("ev-1", "r-1", "Oral", "9b", null, null, null),
            SelectEvaluationByIdWithStudents("ev-1", "r-1", "Oral", "9b", "st-0", "Lena", 0L),
        )

        val mapped = sut.fromEvaluationByIdRows(rows)

        assertEquals("ev-1", mapped?.id)
        assertEquals("r-1", mapped?.rubricId)
        assertEquals("Oral", mapped?.name)
        assertEquals("9b", mapped?.groupName)
        assertEquals(
            kotlinx.collections.immutable.persistentListOf(
                Student("st-0", "Lena"),
                Student("st-2", "Jonas"),
                Student("st-null-pos", "Zoe"),
            ),
            mapped?.students,
        )
    }

    @Test
    fun fromAllEvaluationRows_and_fromRubricEvaluationRows_group_preserving_insertion_order() {
        val allRows = listOf(
            SelectAllEvaluationsWithStudents("ev-b", "r-1", "Exam B", "9b", "st-2", "Ben", 1L),
            SelectAllEvaluationsWithStudents("ev-a", "r-1", "Exam A", "9a", null, null, null),
            SelectAllEvaluationsWithStudents("ev-b", "r-1", "Exam B", "9b", "st-1", "Anna", 0L),
        )
        val allMapped = sut.fromAllEvaluationRows(allRows)
        assertEquals(listOf("ev-b", "ev-a"), allMapped.map { it.id })
        assertEquals(listOf(Student("st-1", "Anna"), Student("st-2", "Ben")), allMapped[0].students)
        assertTrue(allMapped[1].students.isEmpty())

        val rubricRows = listOf(
            SelectEvaluationsByRubricIdWithStudents("ev-2", "r-2", "Quiz", "10a", "s-1", "Mia", 0L),
        )
        val rubricMapped = sut.fromRubricEvaluationRows(rubricRows)
        assertEquals(1, rubricMapped.size)
        assertEquals("ev-2", rubricMapped.single().id)
        assertEquals(listOf(Student("s-1", "Mia")), rubricMapped.single().students)
    }
}
