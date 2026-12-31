package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.lines
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.rounding
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.student
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.texts
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ClassTableTest {
    private val two = rounding(ShownDecimals.Two)

    @Test
    fun each_percentage_is_written_with_the_scale_of_its_own_evaluation() {
        val wide = GradesFixtures.scale("in" to 0.5, "out" to 0.0)
        val evaluations = persistentListOf(
            evaluation("e1", student("Ana", percentage = 0.806, grade = "in"), gradeScale = wide),
            evaluation("e2", student("Ana", percentage = 0.806, grade = "3")),
        )
        fun rowOfAna(decimals: ShownDecimals) = ClassTable.of(evaluations, texts, rounding(decimals)).lines().last()

        assertEquals(listOf("Ana", "~in", "#81", "~3", "#80"), rowOfAna(ShownDecimals.Whole))
        assertEquals(listOf("Ana", "~in", "#80.6", "~3", "#80.6"), rowOfAna(ShownDecimals.One))
    }

    @Test
    fun every_evaluation_has_a_column_for_the_grade_and_one_for_the_percentage() {
        val table = ClassTable.of(
            persistentListOf(
                evaluation("e1", student("Ana", percentage = 0.877, grade = "2"), student("Ben"), name = "Oral"),
                evaluation("e2", student("Ana"), student("Ben", percentage = 0.5, grade = "4"), name = "Test"),
            ),
            texts,
            two,
        )

        assertEquals(
            listOf(
                listOf("Name", "Oral", "Oral Prozent", "Test", "Test Prozent"),
                listOf("Ana", "~2", "#87.7", "", ""),
                listOf("Ben", "", "", "~4", "#50"),
            ),
            table.lines(),
        )
    }

    @Test
    fun students_of_all_evaluations_are_listed_once_by_name_and_matched_by_id() {
        val table = ClassTable.of(
            persistentListOf(
                evaluation("e1", student("a2", "Ana", percentage = 0.1, grade = "6"), student("z", "Zoe", percentage = 0.2, grade = "5")),
                evaluation(
                    "e2",
                    student("a1", "Ana", percentage = 0.9, grade = "1"),
                    student("b", "Ben", percentage = 0.6, grade = "4"),
                    student("a2", "Ana", percentage = 0.8, grade = "2"),
                ),
            ),
            texts,
            two,
        )

        assertEquals(
            listOf(
                listOf("Ana", "~6", "#10", "~2", "#80"),
                listOf("Ana", "", "", "~1", "#90"),
                listOf("Ben", "", "", "~4", "#60"),
                listOf("Zoe", "~5", "#20", "", ""),
            ),
            table.lines().drop(1),
        )
    }

    @Test
    fun who_left_the_class_comes_last_unless_an_evaluation_still_lists_them() {
        val table = ClassTable.of(
            persistentListOf(
                evaluation("e1", student("Ana", leftClass = true), student("Ben", leftClass = true), student("Zoe")),
                evaluation("e2", student("Ben"), student("Zoe")),
            ),
            texts,
            two,
        )

        assertEquals(listOf("Ben", "Zoe", "Ana"), table.lines().drop(1).map { it.first() })
    }

    @Test
    fun evaluations_with_the_same_name_are_numbered() {
        val names = listOf("Test", "Oral", "Test", "Test")
        val table = ClassTable.of(
            persistentListOf(*names.mapIndexed { i, name -> evaluation("e$i", name = name) }.toTypedArray()),
            texts,
            two,
        )

        assertEquals(
            listOf(
                "Name", "Test", "Test Prozent", "Oral", "Oral Prozent",
                "Test (2)", "Test (2) Prozent", "Test (3)", "Test (3) Prozent",
            ),
            table.lines().single(),
        )
    }

    @Test
    fun a_number_another_evaluation_has_in_its_name_is_skipped() {
        val names = listOf("Test", "Test", "Test (2)")
        val table = ClassTable.of(
            persistentListOf(*names.mapIndexed { i, name -> evaluation("e$i", name = name) }.toTypedArray()),
            texts,
            two,
        )

        assertEquals(
            listOf("Name", "Test", "Test Prozent", "Test (3)", "Test (3) Prozent", "Test (2)", "Test (2) Prozent"),
            table.lines().single(),
        )
    }
}
