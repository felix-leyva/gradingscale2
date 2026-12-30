package de.felixlf.gradingscale2.coachmark

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.TestGradeScales
import de.felixlf.gradingscale2.navigation.walk
import de.felixlf.gradingscale2.uicomponents.coachmark.COACH_MARK_CUT_OUT_TAG
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

private const val WEIGHTED_MARK = "The final grade uses the scale you choose here."
private const val IMPORT_MARK = "Filter by your country."
private const val RUBRICS_MARK = "Create your rubric with its criteria and levels."
private const val CLASSES_MARK = "Create a class and add your students."
private const val ALL_STUDENTS_MARK = "Each student is stored once, even if they are in several classes."

/** When the marks of a section start by themselves (#352): only once there is something to explain. */
@OptIn(ExperimentalTestApi::class)
class CoachMarkSectionStatesTest {
    private val allScreens = CoachMarkScreen.entries.toSet()

    private fun CoachMarkTestWorld.walkIn(screen: CoachMarkScreen, steps: PathSteps.(ComposeUiTest) -> Unit) =
        NavTestApp(modules).walk { test ->
            showScreen(screen)
            steps(test)
        }

    /** Neither a mark nor the "?", which would do nothing. */
    private fun ComposeUiTest.assertNothingToExplain() {
        onNodeWithTag(COACH_MARK_CUT_OUT_TAG).assertDoesNotExist()
        onNodeWithContentDescription("Help").assertDoesNotExist()
    }

    @Test
    fun `The weighted calculator explains itself although no scale is chosen yet`() {
        val screen = CoachMarkScreen.WeightedGradeCalculator
        val world = CoachMarkTestWorld(seenAtStart = allScreens - screen, lastSelectedId = null)
        world.walkIn(screen) { test ->
            test.onNodeWithText(WEIGHTED_MARK).assertIsDisplayed()
            tapText("Next")
            tapText("Next")
            tapText("Done")

            assertEquals(allScreens, world.seen.value)
        }
    }

    @Test
    fun `The weighted calculator without scales waits for the first one`() {
        val screen = CoachMarkScreen.WeightedGradeCalculator
        val world = CoachMarkTestWorld(seenAtStart = allScreens - screen, scales = persistentListOf())
        world.walkIn(screen) { test ->
            test.assertNothingToExplain()
            assertEquals(allScreens - screen, world.seen.value)

            test.runOnIdle { world.scales.value = persistentListOf(TestGradeScales.first) }
            test.waitForIdle()

            test.onNodeWithText(WEIGHTED_MARK).assertIsDisplayed()
        }
    }

    @Test
    fun `Import that could not load explains itself after Retry`() {
        val world = CoachMarkTestWorld(seenAtStart = allScreens - CoachMarkScreen.Import)
        val loaded = world.remoteScales
        world.remoteScales = RemoteError(code = 503, message = "offline").left()
        world.walkIn(CoachMarkScreen.Import) { test ->
            test.onNodeWithText("Error loading data").assertIsDisplayed()
            test.assertNothingToExplain()

            world.remoteScales = loaded
            tapText("Retry")

            test.onNodeWithText(IMPORT_MARK).assertIsDisplayed()
            tapText("Next")
            tapText("Done")
            assertEquals(allScreens, world.seen.value)
        }
    }

    @Test
    fun `Import without a single scale has nothing to explain`() {
        val world = CoachMarkTestWorld(seenAtStart = allScreens - CoachMarkScreen.Import)
        world.remoteScales = persistentListOf<CountryGradingScales>().right()
        world.walkIn(CoachMarkScreen.Import) { test ->
            test.onNode(hasText("Filter by country"), useUnmergedTree = true).assertExists()
            test.assertNothingToExplain()
            assertEquals(allScreens - CoachMarkScreen.Import, world.seen.value)
        }
    }

    @Test
    fun `The only mark of Rubrics has nothing to skip, and the other parts still show theirs`() {
        val parts = setOf(CoachMarkScreen.Evaluations, CoachMarkScreen.Rubrics, CoachMarkScreen.Classes)
        val world = CoachMarkPartsWorld(seenAtStart = allScreens - parts)
        NavTestApp(world.modules).walk { test ->
            showScreen(CoachMarkScreen.Rubrics)
            test.onNodeWithText("1 of 1").assertIsDisplayed()
            test.onNodeWithText("Skip").assertDoesNotExist()
            tapText("Done")
            assertEquals(allScreens - parts + CoachMarkScreen.Rubrics, world.seen.value)

            listOf(CoachMarkScreen.Evaluations, CoachMarkScreen.Classes).forEach { screen ->
                showScreen(screen)
                test.onNodeWithText("1 of 2").assertIsDisplayed()
                tapText("Skip")
            }
            assertEquals(allScreens, world.seen.value)
        }
    }

    /** "All students" stands below the classes and is not in view then. */
    @Test
    fun `More classes than fit do not keep the marks from starting`() {
        val world = CoachMarkPartsWorld(seenAtStart = allScreens - CoachMarkScreen.Classes).withManyClasses()
        NavTestApp(world.modules).walk(widthDp = 320, heightDp = 640) { test ->
            showScreen(CoachMarkScreen.Classes)

            test.onNodeWithText(CLASSES_MARK).assertIsDisplayed()
            tapText("Next")
            test.onNodeWithText(ALL_STUDENTS_MARK).assertIsDisplayed()
        }
    }

    @Test
    fun `Classes that are all archived are explained too`() {
        val world = CoachMarkPartsWorld(seenAtStart = allScreens - CoachMarkScreen.Classes).withOnlyAnArchivedClass()
        NavTestApp(world.modules).walk { test ->
            showScreen(CoachMarkScreen.Classes)

            test.onNodeWithText(CLASSES_MARK).assertIsDisplayed()
        }
    }

    @Test
    fun `An open rubric or class has no marks, only the list below it`() {
        val world = CoachMarkPartsWorld(seenAtStart = allScreens - CoachMarkScreen.Rubrics - CoachMarkScreen.Classes)
        NavTestApp(world.modules).walk { test ->
            showScreen(CoachMarkScreen.Evaluations)
            go { open(EditRubricRoute(RUBRIC_ID)) }
            test.assertNothingToExplain()
            back()
            test.onNodeWithText(RUBRICS_MARK).assertIsDisplayed()
            tapText("Done")

            go { openClass(CLASS_ID) }
            test.assertNothingToExplain()
            back()
            test.onNodeWithText(CLASSES_MARK).assertIsDisplayed()
        }
    }
}
