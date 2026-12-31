package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.lines
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.rounding
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.student
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.texts
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlin.test.Test
import kotlin.test.assertEquals

class EvaluationTableTest {
    private val twoCriteria = listOf(GradedCriterion("Range", null), GradedCriterion("Accents", "Grammar"))

    private val two = rounding(ShownDecimals.Two)

    @Test
    fun one_row_per_student_and_one_column_per_criterion() {
        val grades = evaluation(
            "e",
            student("Zoe", levels = listOf("1", null)),
            student("Ana", levels = listOf("2", "3"), percentage = 0.877, grade = "2"),
            student("Ben", levels = listOf(null, null)),
            criteria = twoCriteria,
        )

        assertEquals(
            listOf(
                listOf("Name", "Range", "Accents", "Prozent", "Note"),
                listOf("Zoe", "~1", "", "", ""),
                listOf("Ana", "~2", "~3", "#87.7", "~2"),
                listOf("Ben", "", "", "", ""),
            ),
            EvaluationTable.of(grades, showsCriteria = true, texts, two).lines(),
        )
    }

    @Test
    fun without_criteria_only_the_result_is_left() {
        val grades = evaluation("e", student("Ana", levels = listOf("2", "3"), percentage = 0.5, grade = "4"), criteria = twoCriteria)

        assertEquals(
            listOf(listOf("Name", "Prozent", "Note"), listOf("Ana", "#50", "~4")),
            EvaluationTable.of(grades, showsCriteria = false, texts, two).lines(),
        )
    }

    @Test
    fun only_criteria_with_the_same_name_say_where_they_belong() {
        val criteria = listOf(
            GradedCriterion("Range", null),
            GradedCriterion("Form", "Text 1"),
            GradedCriterion("Length", "Text 1"),
            GradedCriterion("Form", "Text 2"),
            GradedCriterion("Form", null),
        )

        val header = EvaluationTable.of(evaluation("e", criteria = criteria), showsCriteria = true, texts, two).lines().single()

        assertEquals(listOf("Name", "Range", "Text 1: Form", "Length", "Text 2: Form", "Form", "Prozent", "Note"), header)
    }

    @Test
    fun the_percentage_never_shows_a_threshold_which_the_grade_has_not_reached() {
        val percentages = listOf(0.8099999999999999, 0.80999, 0.91, 1.0, 0.0)
        val grades = evaluation("e", *percentages.map { student("s$it", percentage = it, grade = "x") }.toTypedArray())

        val cells = EvaluationTable.of(grades, showsCriteria = false, texts, two).lines().drop(1).map { it[1] }

        assertEquals(listOf("#81", "#80.99", "#91", "#100", "#0"), cells)
    }

    @Test
    fun the_percentage_follows_the_chosen_decimals_and_the_scale_of_the_evaluation() {
        val students = listOf(0.8766, 0.806).map { student("s$it", percentage = it, grade = "x") }.toTypedArray()
        fun percents(decimals: ShownDecimals, scale: GradeScale? = GradesFixtures.german) = EvaluationTable
            .of(evaluation("e", *students, gradeScale = scale), showsCriteria = false, texts, rounding(decimals))
            .lines().drop(1).map { it[1] }

        // "81" would be the next grade of the German scale, but not of one without that threshold.
        assertEquals(listOf("#88", "#80"), percents(ShownDecimals.Whole))
        assertEquals(listOf("#88", "#81"), percents(ShownDecimals.Whole, GradesFixtures.scale("in" to 0.5, "out" to 0.0)))
        assertEquals(listOf("#87.7", "#80.6"), percents(ShownDecimals.One))
        assertEquals(listOf("#87.66", "#80.6"), percents(ShownDecimals.Two))
    }

    @Test
    fun a_student_whose_rubric_is_gone_has_a_name_and_nothing_else() {
        val grades = evaluation("e", student("Ana", levels = emptyList()), criteria = emptyList())

        assertEquals(listOf("Ana", "", ""), EvaluationTable.of(grades, showsCriteria = true, texts, two).lines()[1])
    }
}
