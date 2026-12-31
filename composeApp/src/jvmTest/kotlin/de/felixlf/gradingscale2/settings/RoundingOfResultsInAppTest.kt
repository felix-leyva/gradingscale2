package de.felixlf.gradingscale2.settings

import androidx.compose.ui.test.ExperimentalTestApi
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import de.felixlf.gradingscale2.entities.usecases.classes.StudentEvaluationSummary
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.settings.di.settingsFeatureModule
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.TestGradeScales
import de.felixlf.gradingscale2.navigation.walk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The chosen decimals (#398) at the results of rubrics: evaluation, grading, classes and exported grades. What was typed and
 * "See calculation" stay. Ana has 81.15 %, a 1; Ben has 79.6 %, a 2, and 80 % would already be a 1.
 */
@OptIn(ExperimentalTestApi::class)
class RoundingOfResultsInAppTest {
    private val world = EvaluationTestWorld("Ana", "Ben").apply {
        rubrics.value = persistentListOf(
            Rubric(
                id = RUBRIC_ID,
                name = "Oral exam",
                gradeScaleId = TestGradeScales.first.id,
                criteria = persistentListOf(
                    Criterion(
                        id = "speaking",
                        name = "Speaking",
                        weight = 0.6,
                        subCriteria = persistentListOf(Criterion("fluency", "Fluency", 0.5), Criterion("accuracy", "Accuracy", 0.5)),
                    ),
                    Criterion(id = "content", name = "Content", weight = 0.4),
                ),
            ),
        )
        grades.value = gradesOf("Ana", fluency = 0.705, accuracy = 0.8, content = 0.9) +
            gradesOf("Ben", fluency = 0.796, accuracy = 0.796, content = 0.796)
    }
    private val student = module {
        single { GetStudentDetailsUseCase { flowOf(studentDetails) } }
    }
    private val app = NavTestApp(world.modules + settingsFeatureModule + student)

    private val studentDetails = StudentDetails(
        student = Student(id = "Ana", name = "Ana"),
        classes = persistentListOf(ClassRef(CLASS_ID, "9b", archived = false)),
        evaluations = persistentListOf(
            StudentEvaluationSummary(
                evaluationId = EVALUATION_ID,
                evaluationName = EVALUATION_NAME,
                classId = CLASS_ID,
                className = "9b",
                rubricName = "Oral exam",
                leftClass = false,
                hasGrades = true,
                status = StudentGradingStatus.Complete(percentage = 0.8115, grade = null),
                gradeScale = TestGradeScales.first,
            ),
        ),
    )

    private fun gradesOf(studentId: String, fluency: Double, accuracy: Double, content: Double) =
        mapOf("fluency" to fluency, "accuracy" to accuracy, "content" to content).map { (criterionId, percent) ->
            CriterionGrade(EVALUATION_ID, studentId, criterionId, levelKey = "first-1", exactPercent = percent)
        }

    private fun PathSteps.openEvaluation() {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(EvaluationRoute(EVALUATION_ID)) }
    }

    @Test
    fun `The evaluation page follows, and 79,6 never reads as the 80 of the next grade`() = app.walk(WIDE) {
        openEvaluation()
        assertTexts(listOf("81.15%", "79.6%"))

        chooseDecimals("Whole")
        assertTexts(shown = listOf("81%", "79%"), notShown = listOf("81.15%", "79.6%", "80%"))

        chooseDecimals("2 decimals")
        assertTexts(listOf("81.15%", "79.6%"))
    }

    /** The subtotal of Speaking is 75.25 %. The calculation keeps it, so that its sum can be checked. */
    @Test
    fun `While grading the results follow, what was typed and the calculation do not`() = app.walk(WIDE) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { openGrading(EVALUATION_ID, "Ana") }
        assertTexts(shown = listOf("FINAL RESULT", "81.15%", "75.25%", "70.5%", "= 81.15%"), notShown = listOf("81%", "75%"))

        chooseDecimals("Whole")
        assertTexts(shown = listOf("81%", "Grade 2 · 75%", "Grade 2 · 75.25%", "70.5%", "= 81.15%"))

        resizeWindow(widthDp = 400, heightDp = 900)
        assertTexts(shown = listOf("81%", "Grade 2 · 75%", "70.5%"), notShown = listOf("81.15%", "75.25%"))
        tapText("See calculation")
        assertTexts(listOf("Grade 2 · 75.25%", "81.15%"))
    }

    @Test
    fun `The evaluations of a student follow`() = app.walk(WIDE) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(ClassRoute(CLASS_ID)) }
        chooseDecimals("1 decimal")

        tapText("Ana")

        assertTexts(shown = listOf("81.2%"), notShown = listOf("81.15%"))
    }

    @Test
    fun `The exported grades follow, in the preview and in the files`() = app.walk(WIDE) {
        openEvaluation()
        chooseDecimals("Whole")
        tapNamed("Export results")
        assertTexts(shown = listOf("81", "79"), notShown = listOf("81.15", "79.6"))
        tapText(SAVE)

        go { open(ClassRoute(CLASS_ID)) }
        tapText("Export grades")
        tapText("Continue")
        tapText(SAVE)

        assertEquals(2, world.savedFiles.size)
        world.savedFiles.map { it.content.decodeToString() }.forEach { table ->
            val cells = table.lines().map { it.split('|') }
            assertEquals(
                listOf("81" to true, "79" to true),
                listOf("Ana", "Ben").zip(listOf("81", "79")) { name, percent ->
                    percent to cells.single { it.first() == name }.contains(percent)
                },
                table,
            )
        }
    }

    private companion object {
        const val WIDE = 1300
        const val SAVE = "Save Excel file (.xlsx)"
    }
}
