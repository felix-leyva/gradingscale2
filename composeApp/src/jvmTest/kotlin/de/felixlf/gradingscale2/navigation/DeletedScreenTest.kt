package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/** A remembered screen whose data was deleted meanwhile: it says so, and Back leads to the list of its part. */
@OptIn(ExperimentalTestApi::class)
class DeletedScreenTest {
    private val world = EvaluationTestWorld("Anna", "Ben")
    private var app = NavTestApp(world.modules)

    private fun ComposeUiTest.go(change: AppNavController.() -> Unit) = with(app) { navigate(change) }

    /** All three parts are deep, so a change of another stack is never missed. */
    private fun ComposeUiTest.openEveryPart(last: RubricPart) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(EditRubricRoute(RUBRIC_ID)) }
        go { open(ClassRoute(CLASS_ID)) }
        go { openGrading(EVALUATION_ID, "Anna") }
        go { selectPart(last) }
        go { selectTab(Destinations.GradeScaleList) }
    }

    private fun assertBackLeadsToTheList(part: RubricPart, arrow: String) = listOf(false, true).forEach { usesSystemBack ->
        app = NavTestApp(world.modules)
        app.walk { test ->
            test.openEveryPart(last = part)
            if (part == RubricPart.Rubrics) with(app) { test.endProcessAndReopen() }
            val before = state
            tapTab("Rubrics & Classes")
            test.onNodeWithText(MESSAGES.getValue(part)).assertIsDisplayed()

            if (usesSystemBack) back() else tapNamed(arrow)

            assertAtList(part)
            RubricPart.entries.filter { it != part }.forEach { assertEquals(before.stackOf(it), state.stackOf(it)) }
        }
    }

    @Test
    fun `A deleted class`() {
        world.isClassDeleted.value = true
        assertBackLeadsToTheList(RubricPart.Classes, arrow = "Back to classes")
    }

    /** An open editor reads its rubric once, so only one that starts again can miss it: another device deleted it. */
    @Test
    fun `A deleted rubric`() {
        world.rubrics.value = persistentListOf()
        assertBackLeadsToTheList(RubricPart.Rubrics, arrow = "Back to rubrics")
    }

    /**
     * The whole path with a copy whose save failed, because a save inserts a rubric that is gone. That the saver itself refuses
     * is proven in RubricAutoSaverTest and EditRubricUIModelTest: here the busy session already stops the save on hide.
     */
    @Test
    fun `The editor deletes its rubric with unsaved typing, and nothing brings it back`() = app.walk { test ->
        test.openEveryPart(last = RubricPart.Rubrics)
        val before = state
        world.evaluations.value = emptyMap()
        tapTab("Rubrics & Classes")
        world.failsToSave = true
        test.onNode(hasSetTextAction() and hasText("Oral exam")).performTextReplacement("Oral exam X")
        letPass(1_000)
        world.failsToSave = false
        val tried = world.savedRubrics.toList()
        assertEquals("Oral exam X", tried.last().name)

        confirmDeletion("Oral exam X")

        assertAtList(RubricPart.Rubrics)
        letPass(5_000)
        assertEquals(emptyList(), world.rubrics.value.toList())
        assertEquals(tried, world.savedRubrics.toList())
        test.onNodeWithText("Oral exam", substring = true).assertDoesNotExist()
        listOf(RubricPart.Evaluations, RubricPart.Classes).forEach { assertEquals(before.stackOf(it), state.stackOf(it)) }
    }

    @Test
    fun `A deletion that ends in another tab does not pull the user back`() = app.walk { test ->
        test.openEveryPart(last = RubricPart.Rubrics)
        world.evaluations.value = emptyMap()
        tapTab("Rubrics & Classes")
        val gate = CompletableDeferred<Unit>()
        world.slowSave = gate
        confirmDeletion("Oral exam")
        assertEquals(1, world.rubrics.value.size, "the deletion still waits")
        go { selectTab(Destinations.GradeScaleCalculator) }
        val before = state

        test.runOnIdle { gate.complete(Unit) }
        test.waitForIdle()

        assertEquals(emptyList(), world.rubrics.value.toList())
        assertEquals(Destinations.GradeScaleCalculator, state.tab)
        listOf(RubricPart.Evaluations, RubricPart.Classes).forEach { assertEquals(before.stackOf(it), state.stackOf(it)) }
        tapTab("Rubrics & Classes")
        assertAtList(RubricPart.Rubrics)
        test.onNodeWithText("Delete “Oral exam”?").assertDoesNotExist()
        letPass(5_000)
        assertEquals(emptyList(), world.rubrics.value.toList())
    }

    private fun PathSteps.confirmDeletion(rubricName: String) {
        tapNamed("More options")
        tapText("Delete rubric")
        test.onNodeWithText("Delete “$rubricName”?").assertIsDisplayed()
        tapText("Delete rubric")
    }

    @Test
    fun `A deleted evaluation, from its student and from itself`() = app.walk { test ->
        test.openEveryPart(last = RubricPart.Evaluations)
        world.evaluations.value = emptyMap()
        tapTab("Rubrics & Classes")
        test.onNodeWithText(MESSAGES.getValue(RubricPart.Evaluations)).assertIsDisplayed()

        tapNamed("Back to the evaluation")
        assertEquals(listOf<NavKey>(EvaluationRoute(EVALUATION_ID)), state.evaluations.toList())
        test.onNodeWithText(MESSAGES.getValue(RubricPart.Evaluations)).assertIsDisplayed()

        tapNamed("Back to evaluations")
        assertAtList(RubricPart.Evaluations)
        assertEquals(listOf<NavKey>(ClassRoute(CLASS_ID)), state.classes.toList())
        assertEquals(listOf<NavKey>(EditRubricRoute(RUBRIC_ID)), state.rubrics.toList())
    }

    /** The editor is hidden behind the student that was opened from it while the scale is deleted in Grades List. */
    @Test
    fun `The scale of a hidden editor is deleted`() = app.walk { test ->
        val stored = world.rubrics.value.single()
        val scale = world.gradeScales.value.single { it.id == stored.gradeScaleId }
        test.openEveryPart(last = RubricPart.Rubrics)
        world.savedRubrics.clear()
        world.gradeScales.value = world.gradeScales.value.filter { it != scale }.toImmutableList()

        tapTab("Rubrics & Classes")

        assertTitle("Oral exam")
        test.onNodeWithText("The grading scale of this rubric was deleted. Choose another one.").assertIsDisplayed()
        val withLevels = stored.copy(deletedScaleLevels = Levels.copyOf(scale))
        assertEquals(listOf(withLevels), world.savedRubrics.toList(), "only the levels that its descriptors need were added")

        test.onNode(hasSetTextAction() and hasText("Oral exam")).performTextReplacement("Oral exam 2")
        tapNamed("Back to rubrics")

        assertAtList(RubricPart.Rubrics)
        assertEquals(listOf(withLevels, withLevels.copy(name = "Oral exam 2")), world.savedRubrics.toList())
    }

    private companion object {
        val MESSAGES = mapOf(
            RubricPart.Evaluations to "This evaluation no longer exists.",
            RubricPart.Rubrics to "This rubric no longer exists.",
            RubricPart.Classes to "This class no longer exists.",
        )
    }
}
