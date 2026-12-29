package de.felixlf.gradingscale2.export

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import de.felixlf.gradingscale2.account.accountTripwires
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.walk
import kotlin.test.Test
import kotlin.test.assertEquals

/** From each button to the saved file, in the whole app of a release: without accounts. */
@OptIn(ExperimentalTestApi::class)
class ExportInAppTest {
    private val world = EvaluationTestWorld("Ana", "Ben")
    private val app = NavTestApp(world.modules + accountTripwires)

    private fun PathSteps.assertSavedOnceAndClosed(fileName: String) {
        assertEquals(listOf(fileName), world.savedFiles.map { it.name })
        assertEquals(1, world.shownMessages.size)
        test.onNode(isDialog()).assertDoesNotExist()
        test.onNodeWithText(SAVE).assertDoesNotExist()
    }

    private fun evaluationIsSaved(widthDp: Int, heightDp: Int) = app.walk(widthDp, heightDp) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(EvaluationRoute(EVALUATION_ID)) }

        tapNamed("Export results")
        tapText(SAVE)

        assertSavedOnceAndClosed("$EVALUATION_NAME 9b.xlsx")
    }

    @Test
    fun anEvaluation_isSavedFromItsPage_onAPhone() = evaluationIsSaved(widthDp = 400, heightDp = 900)

    @Test
    fun anEvaluation_isSavedFromItsPage_onADesktop() = evaluationIsSaved(widthDp = 1200, heightDp = 900)

    @Test
    fun theWholeEvaluation_isSavedWhileAStudentIsGraded() = app.walk(widthDp = 1200) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { openGrading(EVALUATION_ID, "Ana") }

        tapText("Export")
        test.onNodeWithText("$EVALUATION_NAME · 9b · this evaluation only").assertExists()
        tapText(SAVE)

        assertSavedOnceAndClosed("$EVALUATION_NAME 9b.xlsx")
        assertEquals(true, "Ben" in world.savedFiles.single().content.decodeToString())
    }

    @Test
    fun aClass_isSavedFromItsSheet() = app.walk {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(ClassRoute(CLASS_ID)) }

        tapNamed("More actions for 9b")
        tapText("Export grades")
        tapText("Continue")
        tapText(SAVE)

        assertSavedOnceAndClosed("9b grades.xlsx")
    }

    @Test
    fun aClass_isSavedFromItsHeader_nextToTheListOfClasses() = app.walk(widthDp = 1400) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { selectPart(RubricPart.Classes) }

        tapText("Export grades")
        tapText("Continue")
        tapText(SAVE)

        assertSavedOnceAndClosed("9b grades.xlsx")
    }

    private companion object {
        const val SAVE = "Save Excel file (.xlsx)"
    }
}
