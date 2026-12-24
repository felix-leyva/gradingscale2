package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.isSpecified
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.TestGradeScales
import de.felixlf.gradingscale2.navigation.TestSystemBars
import de.felixlf.gradingscale2.navigation.WIZARD_DESCRIPTOR
import de.felixlf.gradingscale2.navigation.fillWizardUpTo
import de.felixlf.gradingscale2.navigation.openWizard
import de.felixlf.gradingscale2.navigation.walk
import de.felixlf.gradingscale2.navigation.writeDescriptor
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What the real bars, rails and system bars leave of a small phone for the real screens (#68, AC-4 and AC-5). The minimums
 * are the ones of GradingViewportTest and EvaluationViewportTest of the rubric feature. Never lower one.
 */
@OptIn(ExperimentalTestApi::class)
class SpaceInAppTest {
    private data class Phone(val width: Int, val height: Int, val fontScale: Float, val systemBars: TestSystemBars) {
        override fun toString() = "$width x $height at ${(fontScale * 100).toInt()} %, $systemBars"
    }

    private fun upright(width: Int, vararg fontScales: Float) =
        fontScales.map { Phone(width, height = 640, it, TestSystemBars.UprightThreeButtons) }

    private val onItsSide = listOf(
        TestSystemBars.SidewaysGestures,
        TestSystemBars.SidewaysThreeButtons,
        TestSystemBars.SidewaysThreeButtonsLeft,
    ).map { Phone(width = 640, height = 360, fontScale = 2f, systemBars = it) }

    /** The longest result of the scales that come with the app, for the longest name. */
    private fun worldWithResult(studentName: String) = EvaluationTestWorld(studentName, "Ben").apply {
        gradeScales.value = gradeScales.value.map { scale ->
            val grades = scale.grades.mapIndexed { index, grade -> if (index == 0) grade.copy(namedGrade = "G2+") else grade }
            scale.copy(grades = grades.toPersistentList())
        }.toImmutableList()
        // Enough of them to fill the screen: a short list would only be as high as it is.
        val criteria = List(4) { Criterion(id = "c$it", name = "Criterion $it", weight = 0.25) }.toPersistentList()
        rubrics.value = persistentListOf(rubrics.value.single().copy(criteria = criteria))
        val best = gradeScales.value.first { it.id == rubrics.value.single().gradeScaleId }.grades.first()
        grades.value = criteria.map { CriterionGrade(EVALUATION_ID, studentName, it.id, levelKey = best.uuid, exactPercent = 0.8888) }
    }

    private fun assertRoomForGrading(phone: Phone, minRoom: Dp) = listOf("Anna", LONGEST_NAME).forEach { name ->
        val world = worldWithResult(name)
        NavTestApp(world.modules, phone.systemBars).walk(phone.width, phone.height, phone.fontScale) {
            go { selectTab(Destinations.RubricsAndClasses) }
            go { openGrading(EVALUATION_ID, name) }
            // The whole result bar is a button; the criterion shows the same number.
            test.onNode(hasText("88.88%", substring = true) and hasClickAction() and !hasContentDescription("Grade ", true)).assertExists()
            assertLit(RubricPart.Evaluations)
            assertRoom("$phone, $name", minRoom)
        }
    }

    private fun PathSteps.assertRoom(case: String, minRoom: Dp) {
        val list = test.onNode(hasScrollToIndexAction()).getUnclippedBoundsInRoot()
        assertTrue(list.height >= minRoom, "$case: ${list.height} left from ${list.top} to ${list.bottom}, needs $minRoom")
    }

    @Test
    fun `Grading upright at 200, 149 and 130 percent text`() =
        upright(width = 320, 2f, 1.49f, 1.3f).forEach { assertRoomForGrading(it, minRoom = 280.dp) }

    @Test
    fun `Grading upright at 100 percent text`() = upright(width = 360, 1f).forEach { assertRoomForGrading(it, minRoom = 280.dp) }

    @Test
    fun `Grading on its side at 200 percent text`() = onItsSide.forEach { assertRoomForGrading(it, minRoom = 160.dp) }

    @Test
    fun `The students of an evaluation`() = (upright(width = 320, 2f, 1.49f, 1.3f) + onItsSide).forEach { phone ->
        val world = EvaluationTestWorld(LONGEST_NAME, "Ben").apply {
            evaluations.value = mapOf(EVALUATION_ID to "Presentation of the reading project, second term, with a short discussion")
            val rubricName = "Essay on the causes of the First World War, years 11 and 12"
            rubrics.value = persistentListOf(rubrics.value.single().copy(name = rubricName))
        }
        NavTestApp(world.modules, phone.systemBars).walk(phone.width, phone.height, phone.fontScale) {
            go { selectTab(Destinations.RubricsAndClasses) }
            go { open(EvaluationRoute(EVALUATION_ID)) }
            assertRoom("$phone", minRoom = if (phone.height == 640) 240.dp else 160.dp)
        }
    }

    /**
     * "Duplicate" and "Use for evaluation" in the editor. In a low window they are fixed only while they share one row;
     * stacked they would take 129 of the 254 dp for the rubric on a phone on its side at 200 % text.
     */
    @Test
    fun `In a low window the buttons of the editor never take the room of the rubric`() = listOf(
        Phone(914, 411, 1f, TestSystemBars.SidewaysGestures) to true,
        Phone(640, 360, 1f, TestSystemBars.SidewaysThreeButtons) to true,
        Phone(640, 360, 2f, TestSystemBars.SidewaysThreeButtons) to false,
        Phone(360, 400, 1f, TestSystemBars.None) to false,
    ).forEach { (phone, isFixed) ->
        onEditor(phone) {
            val list = test.onNode(hasScrollToIndexAction()).getUnclippedBoundsInRoot()
            val contentBottom = (phone.height - phone.systemBars.bottom).dp
            if (isFixed) {
                val (duplicate, use) = editorButtons().map { it.assertIsDisplayed().getUnclippedBoundsInRoot() }
                assertEquals(duplicate.top, use.top, "$phone")
                assertTrue(contentBottom - list.bottom <= 60.dp, "$phone: buttons from ${list.bottom} to $contentBottom")
            } else {
                assertEquals(contentBottom, list.bottom, "$phone")
                editorButtons().forEach { it.assertDoesNotExist() }
                test.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Use for evaluation"))
                editorButtons().forEach { it.assertIsDisplayed() }
                tapText("Use for evaluation")
                test.onNodeWithText("Rubric “Oral exam”").assertExists()
            }
        }
    }

    @Test
    fun `Upright the buttons of the editor stay in view at every text size`() =
        (upright(width = 360, 1f) + upright(width = 320, 1f, 1.3f, 2f)).forEach { phone ->
            onEditor(phone) {
                editorButtons().forEach { it.assertIsDisplayed() }
                test.onNode(hasScrollToIndexAction()).performScrollToIndex(2)
                editorButtons().forEach { it.assertIsDisplayed() }
            }
        }

    private fun onEditor(phone: Phone, check: PathSteps.() -> Unit) =
        NavTestApp(EvaluationTestWorld("Anna", "Ben").modules, phone.systemBars).walk(phone.width, phone.height, phone.fontScale) {
            go { selectTab(Destinations.RubricsAndClasses) }
            go { open(EditRubricRoute(RUBRIC_ID)) }
            check()
        }

    private fun PathSteps.editorButtons() = listOf("Duplicate", "Use for evaluation").map { test.onNode(hasText(it) and hasClickAction()) }

    /** The desktop tables of grading and of the descriptors show one row or none in so little height, however wide it is. */
    @Test
    fun `A phone on its side gets the phone layout everywhere, also a large one`() = listOf(
        Triple(914, 411, TestSystemBars.SidewaysGestures),
        Triple(914, 411, TestSystemBars.SidewaysThreeButtons),
        Triple(997, 448, TestSystemBars.None),
        Triple(1280, 479, TestSystemBars.SidewaysGestures),
    ).forEach { (width, height, systemBars) ->
        NavTestApp(worldWithResult("Anna").modules, systemBars).walk(width, height) {
            openWizard()
            fillWizardUpTo(step = 4)
            test.onNode(LIST_ROW).assertIsDisplayed()
            assertCount(hasText("Save as draft"), 0)
            go { openGrading(EVALUATION_ID, "Anna") }
            test.onNode(hasContentDescription("Next student")).assertExists()
            assertCount(hasText("Swap axes"), 0)
            // The class is a screen of its own instead of a pane beside the list.
            tapTab("Classes")
            assertCount(hasText("Editing class", substring = true), 0)
            tap(test.onNode(hasText("9b", substring = true) and hasClickAction()))
            assertEquals(1, state.classes.size)
        }
    }

    /** The scale of six grades of most teachers. Its table needs 848 dp beside the steps. */
    @Test
    fun `The descriptors step has its table from 1220 dp and the list of the phone below, in the same desktop frame`() =
        listOf(920 to false, 1219 to false, 1220 to true, 1280 to true).forEach { (width, isTable) ->
            val world = EvaluationTestWorld("Anna", "Ben").apply { gradeScales.value = persistentListOf(sixGrades()) }
            NavTestApp(world.modules).walk(widthDp = width, heightDp = 800) {
                openWizard()
                fillWizardUpTo(step = 4)
                test.onNodeWithText("Save as draft").assertIsDisplayed()
                test.onNodeWithText("Next: Review").assertIsDisplayed()
                assertCount(LIST_ROW, if (isTable) 0 else 1)
                assertCount(hasText(HELP_WITH_MOUSE, substring = true), if (isTable) 0 else 1)
                assertCount(hasText(HELP_WITH_FINGER, substring = true), 0)
                writeDescriptor()
                tapText("Next: Review")
                tapText("Save rubric")
                assertEquals(listOf(WIZARD_DESCRIPTOR), world.createdRubrics.single().descriptors.map { it.text })
            }
        }

    @Test
    fun `The editor in the desktop frame says click where it has the list of the phone`() {
        val world = EvaluationTestWorld("Anna", "Ben").apply { gradeScales.value = persistentListOf(sixGrades()) }
        NavTestApp(world.modules).walk(widthDp = 1280, heightDp = 800) {
            go { selectTab(Destinations.RubricsAndClasses) }
            go { open(EditRubricRoute(RUBRIC_ID)) }
            assertCount(LIST_ROW, 1)
            assertCount(hasText(HELP_WITH_MOUSE, substring = true), 1)
            assertCount(hasText(HELP_WITH_FINGER, substring = true), 0)
        }
    }

    private fun sixGrades(): GradeScale {
        val grade = TestGradeScales.first.grades.first()
        val grades = listOf(0.92, 0.81, 0.67, 0.5, 0.3, 0.0).mapIndexed { index, percentage ->
            grade.copy(namedGrade = "${index + 1}", percentage = percentage, uuid = "grade-$index")
        }
        return TestGradeScales.first.copy(grades = grades.toPersistentList())
    }

    @Test
    fun `Phone layout up to 919 dp and desktop layout from 920 dp`() = listOf(919 to true, 920 to false).forEach { (width, isPhone) ->
        NavTestApp(EvaluationTestWorld("Anna", "Ben").modules).walk(widthDp = width, heightDp = 800) {
            openWizard()
            fillWizardUpTo(step = 4)
            assertCount(LIST_ROW, if (isPhone) 1 else 0)
            assertCount(hasText(HELP_WITH_FINGER, substring = true), if (isPhone) 1 else 0)
            assertCount(hasText(HELP_WITH_MOUSE, substring = true), 0)
            tapTab("Evaluations")
            go { openGrading(EVALUATION_ID, "Anna") }
            assertCount(hasText("Swap axes"), if (isPhone) 0 else 1)
        }
    }

    /** At 1280 dp only 4 dp are to spare. */
    @Test
    fun `The wizard has three panes from 1276 dp, so also at 1280 dp`() =
        listOf(1280 to true, 1276 to true, 1275 to false).forEach { (width, hasThreePanes) ->
            NavTestApp(EvaluationTestWorld("Anna", "Ben").modules).walk(widthDp = width, heightDp = 800) {
                openWizard()
                fillWizardUpTo(step = 3)
                back()
                val share = test.onNode(hasText("PREVIEW · SHARE OF THE FINAL GRADE")).getUnclippedBoundsInRoot()
                val name = test.onNode(hasSetTextAction() and hasText("Structure")).getUnclippedBoundsInRoot()
                assertEquals(hasThreePanes, share.left.isSpecified && share.left >= name.right, "$width: share $share, name $name")
            }
        }

    private fun PathSteps.assertCount(matcher: SemanticsMatcher, expected: Int) =
        assertEquals(expected, test.onAllNodes(matcher).fetchSemanticsNodes().size)

    private companion object {
        /** One criterion of the descriptors step as on the phone. */
        val LIST_ROW = hasContentDescription("Edit level descriptors of", substring = true)
        const val HELP_WITH_MOUSE = "Click a criterion to write what each grade means"
        const val HELP_WITH_FINGER = "Tap a criterion to write what each grade means"
        const val LONGEST_NAME = "Maximilian Alexander von Hohenstein-Liebenfels"
    }
}
