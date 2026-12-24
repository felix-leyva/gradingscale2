package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilExactlyOneExists
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals

/** One tap on the bars takes a message with "Undo" away before it could be read (#68): it comes back with the screen. */
@OptIn(ExperimentalTestApi::class)
class UndoAfterTabChangeTest {
    private lateinit var world: EvaluationTestWorld

    private fun onPhoneAndDesktop(steps: PathSteps.() -> Unit) = listOf(400 to 1000, 1280 to 1000).forEach { onWindow(it, steps) }

    private fun onWindow(window: Pair<Int, Int>, steps: PathSteps.() -> Unit) {
        world = EvaluationTestWorld("Anna", "Ben").apply {
            val criteria = persistentListOf(
                Criterion(id = "c1", name = "Fluency", weight = 0.5),
                Criterion(id = "c2", name = "Grammar", weight = 0.5),
            )
            rubrics.update { stored -> stored.map { it.copy(criteria = criteria) }.toImmutableList() }
        }
        NavTestApp(world.modules).walk(window.first, window.second) { steps() }
    }

    private fun PathSteps.openEditor() {
        tapTab("Rubrics & Classes")
        tapTab("Rubrics")
        tapText("Oral exam")
    }

    /** Before the grades of a criterion go, the editor asks. */
    private fun PathSteps.deleteGrammar(isGraded: Boolean = false) {
        openEditor()
        tapNamed("Delete Grammar")
        if (isGraded) tapText("Delete and recalculate")
        assertOffers("“Grammar” deleted")
        assertCriteria("Fluency")
    }

    private fun PathSteps.assertOffers(message: String) {
        test.waitUntilExactlyOneExists(hasText(message))
        test.onNodeWithText("Undo").assertIsDisplayed()
    }

    private fun PathSteps.assertOffersNothing() {
        test.mainClock.advanceTimeBy(1_000)
        test.onNodeWithText("Undo").assertDoesNotExist()
    }

    private fun PathSteps.assertCriteria(vararg names: String) = listOf("Fluency", "Grammar", "New sub-criterion").forEach { name ->
        val count = test.onAllNodes(hasSetTextAction() and hasText(name)).fetchSemanticsNodes().size
        assertEquals(if (name in names) 1 else 0, count, name)
    }

    @Test
    fun `The Undo of a deletion is offered again and works, after any tab or part`() = onPhoneAndDesktop {
        deleteGrammar()
        listOf("Calculator" to "Rubrics & Classes", "Classes" to "Rubrics").forEach { (away, back) ->
            tapTab(away)
            assertOffersNothing()
            letPass(11_000)
            tapTab(back)
            assertOffers("“Grammar” deleted")
        }

        tapText("Undo")

        assertCriteria("Fluency", "Grammar")
        tapTab("Calculator")
        assertEquals(listOf("Fluency", "Grammar"), world.rubrics.value.single().criteria.map { it.name })
        tapTab("Rubrics & Classes")
        assertOffersNothing()
    }

    @Test
    fun `A message that ended by itself or was dismissed does not come back`() = onPhoneAndDesktop {
        deleteGrammar()
        test.mainClock.advanceTimeBy(11_000)
        assertOffersNothing()
        leaveAndReturn()
        assertOffersNothing()

        tapNamed("Delete Fluency")
        assertOffers("“Fluency” deleted")
        test.runOnIdle { world.snackbarHostState.currentSnackbarData?.dismiss() }
        leaveAndReturn()
        assertOffersNothing()
    }

    private fun PathSteps.leaveAndReturn() {
        tapTab("Calculator")
        tapTab("Rubrics & Classes")
    }

    @Test
    fun `After Back the editor has forgotten it`() = onPhoneAndDesktop {
        deleteGrammar()
        tapNamed("Back to rubrics")
        tapText("Oral exam")
        assertCriteria("Fluency")
        assertOffersNothing()
    }

    @Test
    fun `After another edit it is not offered again`() = onPhoneAndDesktop {
        deleteGrammar()
        test.onNode(hasSetTextAction() and hasText("Fluency")).performTextReplacement("Speaking")
        leaveAndReturn()
        assertOffersNothing()
    }

    @Test
    fun `The wizard offers it again too`() = onPhoneAndDesktop {
        openWizard()
        fillWizardUpTo(step = 3)
        back()
        tapNamed("Delete $WIZARD_CRITERION")
        assertOffers("“$WIZARD_CRITERION” deleted")

        tapTab("Classes")
        tapTab("Rubrics")

        assertOffers("“$WIZARD_CRITERION” deleted")
        tapText("Undo")
        test.onNode(hasSetTextAction() and hasText(WIZARD_CRITERION)).assertIsDisplayed()
    }

    /** "Fluency" can be graded itself again after "Grammar" was split off it; Undo would delete a grade given meanwhile. */
    @Test
    fun `An Undo that would delete grades given meanwhile is not offered again`() = onPhoneAndDesktop {
        val parent = Criterion(
            id = "main",
            name = "Fluency",
            weight = 1.0,
            subCriteria = persistentListOf(Criterion(id = "c2", name = "Grammar", weight = 1.0)),
        )
        world.rubrics.update { stored -> stored.map { it.copy(criteria = persistentListOf(parent)) }.toImmutableList() }
        openEditor()
        tapNamed("Delete Grammar")
        assertOffers("“Grammar” deleted")
        leaveAndReturn()
        assertOffers("“Grammar” deleted")

        tapTab("Evaluations")
        letPass(11_000)
        world.grades.value = listOf(CriterionGrade(EVALUATION_ID, "Anna", "main", levelKey = "first-1"))
        tapTab("Rubrics")

        assertOffersNothing()
        assertCriteria("Fluency")
    }

    /** The normal case of a rubric in use: the deletion takes its grades along, and Undo brings them back. */
    @Test
    fun `A deletion in a rubric with grades is offered again and brings its grades back`() = onPhoneAndDesktop {
        val grades = listOf("c1", "c2").map { CriterionGrade(EVALUATION_ID, "Anna", it, levelKey = "first-1") }
        world.grades.value = grades
        deleteGrammar(isGraded = true)
        tapTab("Evaluations")
        letPass(11_000)
        assertEquals(grades.take(1), world.grades.value)

        tapTab("Rubrics")
        assertOffers("“Grammar” deleted")
        tapText("Undo")
        letPass(1_000)

        assertCriteria("Fluency", "Grammar")
        assertEquals(grades, world.grades.value)
    }

    /** Without its only grade the scale is free again. Undo would bring that grade back on a level the new scale does not have. */
    @Test
    fun `A new grading scale ends the Undo of the deletion before it`() {
        val onlyGrade = CriterionGrade(EVALUATION_ID, "Anna", "c2", levelKey = "first-1")
        onWindow(400 to 1000) {
            world.grades.value = listOf(onlyGrade)
            deleteGrammar(isGraded = true)
            letPass(1_000)
            tapText("Edit descriptors")
            chooseSecondScale()
            tapText("Back to criteria and weights")
            assertNoUndoOfTheDeletion()
        }
        // Tree and scale side by side: the Undo can still be waiting behind the message of another screen.
        onWindow(1280 to 1000) {
            world.grades.value = listOf(onlyGrade)
            deleteGrammar(isGraded = true)
            tapTab("Classes")
            letPass(1_000)
            showForeignMessage()
            tapTab("Rubrics")
            chooseSecondScale()
            assertNoUndoOfTheDeletion()
        }
    }

    private fun PathSteps.assertNoUndoOfTheDeletion() = repeat(3) {
        test.onNodeWithText("“Grammar” deleted").assertDoesNotExist()
        test.mainClock.advanceTimeBy(11_000)
    }.also { assertEquals(emptyList(), world.grades.value) }

    private fun PathSteps.showForeignMessage() {
        CoroutineScope(Dispatchers.Main).launch { world.snackbarHostState.showSnackbar(FOREIGN, duration = SnackbarDuration.Indefinite) }
        test.waitUntilExactlyOneExists(hasText(FOREIGN))
    }

    /** All messages of the app share one place. */
    @Test
    fun `An Undo that is no longer valid leaves the message of another screen alone`() = onPhoneAndDesktop {
        deleteGrammar()
        tapTab("Classes")
        showForeignMessage()
        tapTab("Rubrics")
        test.onNode(hasSetTextAction() and hasText("Fluency")).performTextReplacement("Speaking")
        test.mainClock.advanceTimeBy(1_000)
        test.onNodeWithText(FOREIGN).assertIsDisplayed()

        test.runOnIdle { world.snackbarHostState.currentSnackbarData?.dismiss() }
        assertOffersNothing()
    }

    @Test
    fun `What is offered again waits for the message of another screen`() = listOf<PathSteps.() -> String>(
        { deleteGrammar().let { "“Grammar” deleted" } },
        { changeScale().let { "Scale is now Scale second." } },
    ).forEach { change ->
        onPhoneAndDesktop {
            val message = change()
            tapTab("Classes")
            showForeignMessage()
            tapTab("Rubrics")
            test.mainClock.advanceTimeBy(1_000)
            test.onNodeWithText(FOREIGN).assertIsDisplayed()

            test.runOnIdle { world.snackbarHostState.currentSnackbarData?.dismiss() }

            assertOffers(message)
        }
    }

    /** 400 x 1000 turned has the rails of a low window, 800 x 1280 turned has the desktop layout. */
    @Test
    fun `Turning the phone brings back no message that has ended`() = listOf(400 to 1000, 800 to 1280).forEach { (short, long) ->
        onWindow(short to long) {
            deleteGrammar()
            repeat(2) {
                resizeWindow(long, short)
                // Not assertIsDisplayed: for the test all beyond the first width is outside the window.
                test.waitUntilExactlyOneExists(hasText("“Grammar” deleted"))
                resizeWindow(short, long)
                assertOffers("“Grammar” deleted")
            }
            test.mainClock.advanceTimeBy(11_000)
            assertOffersNothing()
            resizeWindow(long, short)
            assertOffersNothing()

            resizeWindow(short, long)
            tapNamed("Delete Fluency")
            tapText("Undo")
            resizeWindow(long, short)
            assertOffersNothing()
        }
    }

    private fun PathSteps.changeScale() {
        openEditor()
        chooseSecondScale()
    }

    private fun PathSteps.chooseSecondScale() {
        tapText("Scale first")
        tap(test.onAllNodes(hasText("Scale second", substring = true) and hasClickAction()).onLast())
        assertOffers("Scale is now Scale second.")
    }

    @Test
    fun `The Undo of a new grading scale is offered again and works`() = onPhoneAndDesktop {
        changeScale()
        leaveAndReturn()
        assertOffers("Scale is now Scale second.")

        tapText("Undo")

        test.onNodeWithText("Scale first").assertIsDisplayed()
        leaveAndReturn()
        assertOffersNothing()
        assertEquals(TestGradeScales.first.id, world.rubrics.value.single().gradeScaleId)
    }

    @Test
    fun `The Undo of a new grading scale is not offered when the old one was deleted or grades lock the scale`() =
        listOf<() -> Unit>(
            { world.gradeScales.value = persistentListOf(TestGradeScales.second) },
            { world.grades.value = listOf(CriterionGrade(EVALUATION_ID, "Anna", "c1", levelKey = "second-A")) },
        ).forEach { changeMeanwhile ->
            listOf(0L, 11_000L).forEach { hiddenMillis ->
                onPhoneAndDesktop {
                    changeScale()
                    tapTab("Grades List")
                    letPass(hiddenMillis)
                    changeMeanwhile()
                    tapTab("Rubrics & Classes")
                    assertOffersNothing()
                    test.onNodeWithText("Scale second").assertIsDisplayed()
                }
            }
        }

    private companion object {
        /** Stays until it is dismissed. */
        const val FOREIGN = "Message of another screen"
    }
}
