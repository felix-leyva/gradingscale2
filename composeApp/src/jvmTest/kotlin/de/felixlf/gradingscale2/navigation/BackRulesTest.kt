package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Table 2.2 of the plan of #68, row by row: what the arrow, the system's Back, Esc and a tap on the lit part do. The real
 * screens in the real navigation, by taps and keys only. Each way starts a new app.
 */
@OptIn(ExperimentalTestApi::class)
class BackRulesTest {
    private val phone = 400 to 900
    private val desktop = 1280 to 800

    /** Also a phone on its side and a rail beside the phone layout. */
    private val everyWindow = listOf(phone, 800 to 360, 700 to 900, desktop)

    private val back: PathSteps.() -> Unit = { back() }
    private val escape: PathSteps.() -> Unit = { escape() }

    private fun tapOn(part: RubricPart): PathSteps.() -> Unit = { tapTab(part.name) }

    private fun arrow(contentDescription: String): PathSteps.() -> Unit = { tapNamed(contentDescription) }

    /** Goes to a screen with [open], then one of [ways] at a time, and looks where that led to. */
    private fun row(
        vararg ways: PathSteps.() -> Unit,
        windows: List<Pair<Int, Int>> = listOf(phone, desktop),
        open: PathSteps.() -> Unit,
        expect: PathSteps.(before: AppNavState) -> Unit,
    ) = windows.forEach { (width, height) ->
        ways.forEach { way ->
            val world = EvaluationTestWorld("Anna", "Ben").also { current = it }
            NavTestApp(world.modules).walk(width, height) {
                open()
                val before = state
                way()
                expect(before)
            }
        }
    }

    /** Of the way that runs. */
    private lateinit var current: EvaluationTestWorld

    private fun PathSteps.openPart(part: RubricPart) {
        tapTab("Rubrics & Classes")
        tapTab(part.name)
    }

    private fun PathSteps.openEvaluation() {
        openPart(RubricPart.Evaluations)
        tapText(EVALUATION_NAME)
        assertTitle(EVALUATION_NAME)
    }

    private fun PathSteps.openStudent() {
        openEvaluation()
        tapText("Start grading")
    }

    private fun PathSteps.openEditor() {
        openPart(RubricPart.Rubrics)
        tapText("Oral exam")
        assertTitle("Oral exam")
    }

    private fun PathSteps.assertAtRoot(part: RubricPart) {
        assertAtList(part)
        assertEquals(emptyList(), state.stackOf(part).toList())
    }

    @Test
    fun `Grades List - Back leaves the app`() {
        val app = NavTestApp(EvaluationTestWorld().modules)
        app.run {
            with(app.systemKeys) { pressBack() }
            assertEquals(1, app.systemKeys.leftAppCount)
            assertEquals(AppNavState.Start, app.controller.state)
        }
    }

    @Test
    fun `The other main tabs - Back and Esc lead to Grades List, a tap on the lit tab does nothing`() =
        listOf("Calculator", "Weighted Calculator", "Grade Importer").forEach { tab ->
            row(back, escape, open = { tapTab(tab) }) { before ->
                assertEquals(before.copy(tab = Destinations.GradeScaleList), state)
            }
            row({ tapTab(tab) }, open = { tapTab(tab) }) { before -> assertEquals(before, state) }
        }

    @Test
    fun `The three lists - Back and Esc lead to Grades List, a tap on the lit part or tab does nothing`() =
        RubricPart.entries.forEach { part ->
            row(back, escape, open = { openPart(part) }) { before ->
                assertEquals(before.copy(tab = Destinations.GradeScaleList), state)
            }
            row(tapOn(part), { tapTab("Rubrics & Classes") }, open = { openPart(part) }) { before ->
                assertEquals(before, state)
                assertAtRoot(part)
            }
        }

    @Test
    fun `Evaluation - all four lead to the list`() =
        row(arrow("Back to evaluations"), back, escape, tapOn(RubricPart.Evaluations), windows = everyWindow, open = { openEvaluation() }) {
            assertAtRoot(RubricPart.Evaluations)
        }

    @Test
    fun `Student - the arrow, Back and Esc lead to the evaluation`() =
        row(arrow("Back to $EVALUATION_NAME"), back, escape, open = { openStudent() }) { assertAtEvaluation() }

    @Test
    fun `Student - a tap on the lit part leads to the list`() =
        row(tapOn(RubricPart.Evaluations), open = { openStudent() }) { assertAtRoot(RubricPart.Evaluations) }

    @Test
    fun `Student after Next or Previous - the arrow, Back and Esc lead to the evaluation, a tap on the lit part to the list`() =
        // The phone has arrows, the desktop words. Both ways lead from Anna to Ben: there are only the two.
        listOf(listOf("Next student"), listOf("Previous student", "Previous")).forEach { names ->
            val open: PathSteps.() -> Unit = {
                openStudent()
                val isNamed = names.map { hasText(it) or hasContentDescription(it) }.reduce { one, other -> one or other }
                tap(test.onNode(hasClickAction() and isNamed))
                test.onAllNodes(hasText("Ben", substring = true)).onFirst().assertIsDisplayed()
            }
            row(arrow("Back to $EVALUATION_NAME"), back, escape, open = open) { assertAtEvaluation() }
            row(tapOn(RubricPart.Evaluations), open = open) { assertAtRoot(RubricPart.Evaluations) }
        }

    @Test
    fun `Student from the student menu - the arrow, Back and Esc lead to the evaluation, a tap on the lit part to the list`() {
        val open: PathSteps.() -> Unit = {
            openStudent()
            tap(test.onNode(hasText("Anna") and hasClickAction()))
            tap(test.onNode(hasText("Ben") and hasClickAction()))
            assertTitle("Ben")
        }
        row(arrow("Back to $EVALUATION_NAME"), back, escape, windows = listOf(phone), open = open) { assertAtEvaluation() }
        row(tapOn(RubricPart.Evaluations), windows = listOf(phone), open = open) { assertAtRoot(RubricPart.Evaluations) }
    }

    private fun PathSteps.assertAtEvaluation() {
        assertTitle(EVALUATION_NAME)
        assertEquals(1, state.evaluations.size)
        assertLit(RubricPart.Evaluations)
        test.onNode(hasText("Start grading")).assertIsDisplayed()
    }

    private val cancel: PathSteps.() -> Unit = { tap(test.onNode(hasContentDescription("Cancel") or hasText("Cancel"))) }

    @Test
    fun `New rubric, step 1 - without content all but the lit part leave at once`() {
        row(cancel, back, escape, open = { openWizard() }) {
            assertAtRoot(RubricPart.Rubrics)
            assertEquals(emptyList(), current.createdRubrics.toList())
        }
        row(tapOn(RubricPart.Rubrics), open = { openWizard() }) { before ->
            assertEquals(before, state)
            assertWizardStep(1)
        }
    }

    @Test
    fun `New rubric, step 1 - with content all but the lit part ask`() {
        val open: PathSteps.() -> Unit = {
            openWizard()
            test.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(WIZARD_RUBRIC)
            test.waitForIdle()
        }
        row(cancel, back, escape, open = open) { before ->
            assertAsks()
            assertEquals(before, state)
            tapText("Keep editing")
            test.onNode(hasSetTextAction() and hasText(WIZARD_RUBRIC)).assertExists()
        }
        row(tapOn(RubricPart.Rubrics), open = open) { assertStillAtStep(1) }
    }

    /** One way through the wizard for Back and one for Esc, which tries the other two rules at each step on the way. */
    @Test
    fun `New rubric, step 5 to 2 - the cross asks, Back and Esc go one step back, the lit part does nothing`() {
        fun fromStepFiveToOne(stepBack: PathSteps.() -> Unit): PathSteps.() -> Unit = {
            (5 downTo 2).forEach { step ->
                assertStillAtStep(step)
                tapTab("Rubrics")
                assertStillAtStep(step)
                cancel()
                assertAsks()
                tapText("Keep editing")
                assertStillAtStep(step)
                stepBack()
            }
        }
        val open: PathSteps.() -> Unit = {
            openWizard()
            fillWizardUpTo(step = 5)
        }
        row(fromStepFiveToOne(back), fromStepFiveToOne(escape), open = open) { before ->
            assertStillAtStep(1)
            assertEquals(before, state)
        }
    }

    @Test
    fun `New rubric while saving - nothing closes it before it is saved`() {
        val open: PathSteps.() -> Unit = {
            openWizard()
            fillWizardUpTo(step = 5)
            current.slowSave = CompletableDeferred()
            tapText("Save rubric")
        }
        row(cancel, back, escape, tapOn(RubricPart.Rubrics), open = open) { before ->
            assertEquals(before, state)
            assertStillAtStep(5)
            test.runOnIdle { current.slowSave?.complete(Unit) }
            assertTitle(WIZARD_RUBRIC)
            assertEquals(1, current.createdRubrics.size)
        }
    }

    private fun PathSteps.assertAsks() {
        test.onNodeWithText("Leave without saving?").assertIsDisplayed()
    }

    private fun PathSteps.assertStillAtStep(step: Int) {
        assertEquals(1, test.onAllNodes(isRoot()).fetchSemanticsNodes().size, "no question")
        assertWizardStep(step)
        assertLit(RubricPart.Rubrics)
    }

    private fun PathSteps.typeName() {
        test.onNode(hasSetTextAction() and hasText("Oral exam")).performTextReplacement(TYPED)
        test.waitForIdle()
    }

    @Test
    fun `Edit rubric - the arrow, Back and Esc save and lead to the list, the lit part does nothing`() {
        val open: PathSteps.() -> Unit = {
            openEditor()
            typeName()
        }
        row(arrow("Back to rubrics"), back, escape, open = open) {
            assertAtRoot(RubricPart.Rubrics)
            assertEquals(listOf(TYPED), current.savedRubrics.map { it.name })
        }
        row(tapOn(RubricPart.Rubrics), open = open) { before ->
            assertEquals(before, state)
            assertTitle(TYPED)
        }
    }

    @Test
    fun `Descriptor view of the phone - the arrow saves and leads to the list, Back and Esc to the criteria`() {
        val open: PathSteps.() -> Unit = {
            openEditor()
            typeName()
            tapText("Edit descriptors")
            test.onNodeWithText(BACK_TO_CRITERIA).assertExists()
        }
        row(arrow("Back to rubrics"), windows = listOf(phone), open = open) {
            assertAtRoot(RubricPart.Rubrics)
            assertEquals(listOf(TYPED), current.savedRubrics.map { it.name })
        }
        row(back, escape, windows = listOf(phone), open = open) { before ->
            assertEquals(before, state)
            assertTitle(TYPED)
            test.onNodeWithText(BACK_TO_CRITERIA).assertDoesNotExist()
        }
        row(tapOn(RubricPart.Rubrics), windows = listOf(phone), open = open) { before ->
            assertEquals(before, state)
            test.onNodeWithText(BACK_TO_CRITERIA).assertExists()
        }
    }

    /** On a desktop the class and the students are panes of the list. */
    @Test
    fun `Class and All students - all four lead to the list`() = mapOf<String, PathSteps.() -> Unit>(
        "class" to { tap(test.onNode(hasText("9b", substring = true) and hasClickAction())) },
        "students" to { tapText("All students") },
    ).values.forEach { openScreen ->
        row(
            arrow("Back to classes"),
            back,
            escape,
            tapOn(RubricPart.Classes),
            windows = everyWindow - desktop,
            open = {
                openPart(RubricPart.Classes)
                openScreen()
                assertEquals(1, state.classes.size)
            },
        ) { assertAtRoot(RubricPart.Classes) }
    }

    @Test
    fun `A dialog or sheet - Back and Esc close only it`() {
        val open: PathSteps.() -> Unit = {
            openEvaluation()
            tapText("Edit class")
            assertTrue(test.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty())
        }
        row(back, escape, open = open) { before ->
            assertEquals(before, state)
            test.onNode(isDialog()).assertDoesNotExist()
            assertAtEvaluation()
        }
    }

    /** Two rules must not both answer one key: wizard and editor take Esc themselves, the rest leaves it to the window. */
    @Test
    fun `Esc is answered once`() {
        row({ assertTrue(escape(), "the wizard takes it") }, open = {
            openWizard()
            fillWizardUpTo(step = 3)
        }) { assertStillAtStep(2) }
        row({ assertFalse(escape(), "the window takes it") }, open = { openEvaluation() }) {
            assertAtRoot(RubricPart.Evaluations)
        }
    }

    private companion object {
        const val TYPED = "Oral exam, spring"
        const val BACK_TO_CRITERIA = "Back to criteria and weights"
    }
}
