package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.germanScale
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class EvaluationResultsBuilderTest {

    private val oral = evaluation("e1", "class-9b", RosterStudent(lena, leftClass = true), RosterStudent(mia), RosterStudent(anna))
    private val annaListening = grade("e1", anna, "c2")
    private val annaSpeaking = grade("e1", anna, "c1")
    private val lenaSpeaking = grade("e1", lena, "c1")

    @Test
    fun results_follow_the_roster_and_leave_out_other_students_and_missing_criteria() {
        val grades = persistentListOf(
            grade("e1", anna, "deleted-criterion"),
            grade("e1", jonas, "c1"),
            annaListening,
            lenaSpeaking,
            annaSpeaking,
        )

        val results = assertNotNull(EvaluationResultsBuilder.build(oral, oralRubric, germanScale, grades))

        assertEquals(oral, results.evaluation)
        assertEquals(oralRubric, results.rubric)
        assertEquals(germanScale, results.gradeScale)
        val gradesInRosterOrder = listOf(
            lena to persistentListOf(lenaSpeaking),
            mia to persistentListOf(),
            anna to persistentListOf(annaListening, annaSpeaking),
        )
        assertEquals(
            gradesInRosterOrder.map { (student, studentGrades) ->
                StudentEvaluationResult(student, studentGrades, RubricCalculator.calculate(oralRubric, germanScale, studentGrades))
            },
            results.studentResults,
        )
        assertEquals(listOf(false, false, true), results.studentResults.map { it.result.isFinal })
    }

    @Test
    fun unknown_without_the_rubric_or_its_own_scale() {
        val grades = persistentListOf(annaSpeaking)

        assertNull(EvaluationResultsBuilder.build(oral, rubric = null, gradeScale = germanScale, grades = grades))
        assertNull(EvaluationResultsBuilder.build(oral, oralRubric, gradeScale = null, grades = grades))
        assertNull(EvaluationResultsBuilder.build(oral, oralRubric, germanScale.copy(id = "scale-before"), grades))
    }
}
