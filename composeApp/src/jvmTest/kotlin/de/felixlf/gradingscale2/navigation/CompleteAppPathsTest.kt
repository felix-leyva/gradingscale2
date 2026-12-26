package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.NEW_EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The ways of a teacher through Rubrics & Classes (#68), by taps only, with
 * the real screens inside the real bars and rails.
 */
@OptIn(ExperimentalTestApi::class)
class CompleteAppPathsTest {
    private val world = EvaluationTestWorld("Anna", "Ben")
    private val app = NavTestApp(world.modules)
    private val evaluation = EvaluationRoute(EVALUATION_ID)

    private fun stackOf(part: RubricPart): List<NavKey> = app.controller.state.stackOf(part)

    /** A phone upright, with a rail, a phone on its side, split screen and a desktop. */
    private fun onEveryNavigation(steps: PathSteps.(ComposeUiTest) -> Unit) =
        listOf(400 to 900, 700 to 900, 640 to 360, 360 to 400, 1280 to 800, 1280 to 560).forEach { (width, height) ->
            NavTestApp(world.modules).walk(width, height, steps = steps)
        }

    @Test
    fun `The first opening shows Evaluations and each part its list`() = onEveryNavigation {
        tapTab("Rubrics & Classes")
        assertAtList(RubricPart.Evaluations)
        tapTab("Classes")
        assertAtList(RubricPart.Classes)
        tapTab("Rubrics")
        assertAtList(RubricPart.Rubrics)
        tapTab("Evaluations")
        assertAtList(RubricPart.Evaluations)
    }

    @Test
    fun `The other tabs show no parts and the last part comes back`() = onEveryNavigation { test ->
        tapTab("Rubrics & Classes")
        tapTab("Rubrics")
        tapTab("Grades List")
        test.onNode(isSelectable() and (hasText("Evaluations") or hasContentDescription("Evaluations"))).assertDoesNotExist()

        tapTab("Rubrics & Classes")

        assertAtList(RubricPart.Rubrics)
        back()
        assertEquals(Destinations.GradeScaleList, state.tab)
    }

    @Test
    fun `Class, evaluation, Back is the list, and the class is still open`() = app.walk { test ->
        tapTab("Rubrics & Classes")
        tapTab("Classes")
        tap(test.onNode(hasText("9b", substring = true) and hasClickAction()))
        assertLit(RubricPart.Classes)

        tapText(EVALUATION_NAME)
        assertTitle(EVALUATION_NAME)
        assertLit(RubricPart.Evaluations)
        assertEquals(listOf<NavKey>(ClassRoute(CLASS_ID)), stackOf(RubricPart.Classes))

        tapNamed("Back to evaluations")
        assertAtList(RubricPart.Evaluations)
        tapTab("Classes")
        assertTitle("9b")
        tapNamed("Back to classes")
        assertAtList(RubricPart.Classes)
    }

    /** On a wide window the class is a pane of its list, so nothing is above the list. */
    @Test
    fun `The evaluation of a class in the wide list opens in Evaluations too`() = app.walk(widthDp = 1280, heightDp = 800) {
        tapTab("Rubrics & Classes")
        tapTab("Classes")
        tapText(EVALUATION_NAME)
        tapNamed("Back to evaluations")
        assertAtList(RubricPart.Evaluations)
        tapTab("Classes")
        assertAtList(RubricPart.Classes)
    }

    @Test
    fun `Editor, Start grading, Back, Back is the list, and the editor is still open`() = listOf(400 to 900, 1280 to 800)
        .forEach { (width, height) ->
            world.evaluations.value = mapOf(EVALUATION_ID to EVALUATION_NAME)
            NavTestApp(world.modules).walk(width, height) { test ->
                tapTab("Rubrics & Classes")
                tapTab("Rubrics")
                tapText("Oral exam")
                assertLit(RubricPart.Rubrics)
                startGradingFromTheEditor(test)

                assertEquals(
                    listOf(EvaluationRoute(NEW_EVALUATION_ID), GradeStudentRoute(NEW_EVALUATION_ID, "Anna")),
                    state.evaluations.toList(),
                )
                assertTitle(if (width == 400) "Anna" else "Term 2 oral")
                back()
                assertTitle("Term 2 oral")
                back()
                assertAtList(RubricPart.Evaluations)
                test.onNodeWithText("Term 2 oral").assertIsDisplayed()

                tapTab("Rubrics")
                assertTitle("Oral exam")
                test.onNode(isDialog()).assertDoesNotExist()
                tapNamed("Back to rubrics")
                assertAtList(RubricPart.Rubrics)
            }
        }

    /** The filter was chosen before, in the list that is hidden while the evaluation is created. */
    @Test
    fun `A new evaluation from the editor is in the list although another filter was chosen`() {
        world.hasArchivedEvaluation = true
        app.walk { test ->
            tapTab("Rubrics & Classes")
            tapText("Archived")
            tapTab("Rubrics")
            tapText("Oral exam")
            startGradingFromTheEditor(test)
            back()
            back()

            assertAtList(RubricPart.Evaluations)
            test.onNodeWithText("Term 2 oral").assertIsDisplayed()
            test.onNode(hasText("9b") and isSelectable()).assertIsSelected()
        }
    }

    /** The editor and the student are both there after Android ended the app. */
    @Test
    fun `The way from the editor survives the end of the process`() = app.walk { test ->
        tapTab("Rubrics & Classes")
        tapTab("Rubrics")
        tapText("Oral exam")
        startGradingFromTheEditor(test)

        with(app) { test.endProcessAndReopen() }

        assertTitle("Anna")
        tapNamed("Back to Term 2 oral")
        tapNamed("Back to evaluations")
        tapTab("Rubrics")
        assertTitle("Oral exam")
        test.onNode(isDialog()).assertDoesNotExist()
    }

    /** The filter comes back with the app, so the list must also know which evaluations it had shown. */
    @Test
    fun `A new evaluation is in the list also when the process ends while grading`() = findsTheNewEvaluation { test ->
        startGradingFromTheEditor(test)
        with(app) { test.endProcessAndReopen() }
        assertTitle("Anna")
    }

    /** The list is not there at all when the evaluation is created. */
    @Test
    fun `A new evaluation is in the list also when the process ends before it is created`() = findsTheNewEvaluation { test ->
        with(app) { repeat(2) { test.endProcessAndReopen() } }
        assertTitle("Oral exam")
        startGradingFromTheEditor(test)
    }

    /** "Archived" is chosen in the list, then [createFromEditor] starts in the editor and ends at the open student. */
    private fun findsTheNewEvaluation(createFromEditor: PathSteps.(ComposeUiTest) -> Unit) {
        world.hasArchivedEvaluation = true
        app.walk { test ->
            tapTab("Rubrics & Classes")
            tapText("Archived")
            tapTab("Rubrics")
            tapText("Oral exam")
            createFromEditor(test)
            back()
            back()

            assertAtList(RubricPart.Evaluations)
            test.onNodeWithText("Term 2 oral").assertIsDisplayed()
            test.onNode(hasText("9b") and isSelectable()).assertIsSelected()
        }
    }

    @Test
    fun `The form over the editor survives the end of the process`() = app.walk { test ->
        tapTab("Rubrics & Classes")
        tapTab("Rubrics")
        tapText("Oral exam")
        fillInNewEvaluation(test)

        with(app) { test.endProcessAndReopen() }

        test.onNode(hasText("Term 2 oral") and hasSetTextAction()).assertIsDisplayed()
        tapText("Start grading")
        assertEquals("Term 2 oral", world.evaluations.value[NEW_EVALUATION_ID])
        assertTitle("Anna")
        back()
        back()
        tapTab("Rubrics")
        assertTitle("Oral exam")
        test.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `The first use without a rubric leads to the wizard and Back to the rubrics`() = onEveryNavigation { test ->
        world.evaluations.value = emptyMap()
        world.rubrics.value = persistentListOf()
        tapTab("Rubrics & Classes")
        tapText("New rubric")
        assertEquals(listOf<NavKey>(CreateRubricRoute), state.rubrics.toList())
        assertEquals(RubricPart.Rubrics, state.part)
        tap(test.onNode(hasContentDescription("Cancel") or hasText("Cancel")))
        assertAtList(RubricPart.Rubrics)
    }

    /** "Continue in Rubrics": a draft is open in the editor and the form does not offer drafts. */
    @Test
    fun `With a draft open the empty list continues in Rubrics`() = app.walk { test ->
        openTheOnlyRubricAsDraft(test)
        tapTab("Evaluations")
        assertAtList(RubricPart.Evaluations)

        tapText("Continue in Rubrics")

        assertTitle("Oral exam")
        assertEquals(listOf<NavKey>(EditRubricRoute(RUBRIC_ID)), state.rubrics.toList())
        assertEquals(emptyList<NavKey>(), state.evaluations.toList())
    }

    @Test
    fun `A draft used for an evaluation is published and stays so when that one is deleted`() = app.walk { test ->
        openTheOnlyRubricAsDraft(test)
        startGradingFromTheEditor(test)
        back()
        tapNamed("Edit details")
        tapText("Delete evaluation")
        tap(test.onNode(hasText("Delete evaluation") and hasAnyAncestor(isDialog())))
        assertAtList(RubricPart.Evaluations)

        assertFalse(world.rubrics.value.single().isDraft)
        test.onNodeWithText("Continue in Rubrics").assertDoesNotExist()
    }

    /** Without a saved rubric the empty list of evaluations asks for one. */
    private fun PathSteps.openTheOnlyRubricAsDraft(test: ComposeUiTest) {
        world.evaluations.value = emptyMap()
        world.rubrics.value = persistentListOf(world.rubrics.value.single().copy(isDraft = true))
        test.waitForIdle()
        tapTab("Rubrics & Classes")
        test.onNodeWithText("New rubric").assertIsDisplayed()
        tapTab("Rubrics")
        tapText("Oral exam")
    }

    @Test
    fun `From the list to a student and back`() = app.walk { test ->
        tapTab("Rubrics & Classes")
        tapText(EVALUATION_NAME)
        assertEquals(listOf<NavKey>(evaluation), state.evaluations.toList())
        tapText("Start grading")
        assertTitle("Anna")
        assertLit(RubricPart.Evaluations)
        tapNamed("Next student")
        assertTitle("Ben")
        tapNamed("Back to $EVALUATION_NAME")
        test.onNodeWithText("Students of 9b").assertIsDisplayed()
        tapNamed("Back to evaluations")
        assertAtList(RubricPart.Evaluations)
    }

    /** "Use for an evaluation" with a name and the class 9b, up to the open student. */
    private fun PathSteps.startGradingFromTheEditor(test: ComposeUiTest) {
        fillInNewEvaluation(test)
        tapText("Start grading")
        test.onAllNodes(isRoot()).fetchSemanticsNodes().let { assertEquals(1, it.size, "the form is closed") }
    }

    private fun PathSteps.fillInNewEvaluation(test: ComposeUiTest) {
        val isPhone = test.onAllNodes(hasText("Use for evaluation")).fetchSemanticsNodes().isNotEmpty()
        tapText(if (isPhone) "Use for evaluation" else "Use for an evaluation")
        test.onNodeWithText("Rubric “Oral exam”").assertIsDisplayed()
        test.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("Term 2 oral")
        if (isPhone) {
            tap(test.onNode(hasText("9b") and isSelectable() and hasAnyAncestor(isDialog())))
        } else {
            tapNamed("Class")
            tap(test.onNode(hasText("9b · 2 students")))
        }
    }
}
