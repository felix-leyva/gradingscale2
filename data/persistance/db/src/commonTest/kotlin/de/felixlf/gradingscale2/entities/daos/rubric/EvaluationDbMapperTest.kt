package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluationDbMapperTest {

    private val sut = EvaluationDbMapper()

    @Test
    fun empty_rows_return_empty_list_or_null() {
        assertTrue(sut.fromEvaluationRows(emptyList()).isEmpty())
        assertNull(sut.fromEvaluationByIdRows(emptyList()))
    }

    @Test
    fun fromEvaluationByIdRows_keeps_the_row_order_and_filters_partial_nulls() {
        val rows = listOf(
            EvaluationJoinRow("ev-1", "r-1", "Oral", "class-9b", "9b", "st-null-pos", "Zoe", null),
            EvaluationJoinRow("ev-1", "r-1", "Oral", "class-9b", "9b", "st-2", "Jonas", 1L),
            EvaluationJoinRow("ev-1", "r-1", "Oral", "class-9b", "9b", null, "MissingId", 0L),
            EvaluationJoinRow("ev-1", "r-1", "Oral", "class-9b", "9b", "st-missing-name", null, 0L),
            EvaluationJoinRow("ev-1", "r-1", "Oral", "class-9b", "9b", null, null, null),
            EvaluationJoinRow("ev-1", "r-1", "Oral", "class-9b", "9b", "st-0", "Lena", 0L),
        )

        val mapped = sut.fromEvaluationByIdRows(rows)

        assertEquals("ev-1", mapped?.id)
        assertEquals("r-1", mapped?.rubricId)
        assertEquals("Oral", mapped?.name)
        assertEquals("class-9b", mapped?.classId)
        assertEquals("9b", mapped?.className)
        assertEquals(
            kotlinx.collections.immutable.persistentListOf(
                RosterStudent(Student("st-null-pos", "Zoe")),
                RosterStudent(Student("st-2", "Jonas"), leftClass = true),
                RosterStudent(Student("st-0", "Lena")),
            ),
            mapped?.students,
        )
    }

    @Test
    fun fromEvaluationRows_groups_preserving_insertion_order() {
        val allRows = listOf(
            EvaluationJoinRow("ev-b", "r-1", "Exam B", "class-9b", "9b", "st-2", "Ben", 1L),
            EvaluationJoinRow("ev-a", "r-1", "Exam A", "class-9a", "9a", null, null, null),
            EvaluationJoinRow("ev-b", "r-1", "Exam B", "class-9b", "9b", "st-1", "Anna", 0L),
        )
        val allMapped = sut.fromEvaluationRows(allRows)
        assertEquals(listOf("ev-b", "ev-a"), allMapped.map { it.id })
        assertEquals(
            listOf(RosterStudent(Student("st-2", "Ben"), leftClass = true), RosterStudent(Student("st-1", "Anna"))),
            allMapped[0].students,
        )
        assertEquals(listOf("9b", "9a"), allMapped.map { it.className })
        assertTrue(allMapped[1].students.isEmpty())

        val rubricRows = listOf(
            EvaluationJoinRow("ev-2", "r-2", "Quiz", "class-10a", "10a", "s-1", "Mia", 0L),
        )
        val rubricMapped = sut.fromEvaluationRows(rubricRows)
        assertEquals(1, rubricMapped.size)
        assertEquals("ev-2", rubricMapped.single().id)
        assertEquals(listOf(RosterStudent(Student("s-1", "Mia"))), rubricMapped.single().students)
        assertEquals("class-10a", rubricMapped.single().classId)
    }
}
