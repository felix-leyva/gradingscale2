package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.TestSystemBars
import de.felixlf.gradingscale2.navigation.partOf
import de.felixlf.gradingscale2.navigation.walk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Where footer, snackbar and coloured title of the real screens end between the real bars, rails and system bars (#68). */
@OptIn(ExperimentalTestApi::class)
class EditingScreensInAppTest {
    private val world = EvaluationTestWorld("Anna", "Ben")

    /** The lowest button of each screen that edits. */
    private val footerButtons = mapOf<NavKey, String>(
        CreateRubricRoute to "Next",
        EditRubricRoute(RUBRIC_ID) to "Use for evaluation",
        ClassRoute(CLASS_ID) to "Add students",
    )

    private fun PathSteps.show(route: NavKey) {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { if (route is GradeStudentRoute) openGrading(route.evaluationId, route.studentId) else open(route) }
    }

    private fun PathSteps.footerBounds(text: String): DpRect =
        test.onNode((hasText(text) or hasContentDescription(text, substring = true)) and hasClickAction()).getUnclippedBoundsInRoot()

    private fun boundsWith(systemBars: TestSystemBars, height: Int, route: NavKey, keyboardHeight: Int = 0): DpRect {
        var bounds: DpRect? = null
        NavTestApp(world.modules, systemBars).let { app ->
            app.keyboardHeight = keyboardHeight
            app.walk(widthDp = 360, heightDp = height) {
                show(route)
                bounds = footerBounds(footerButtons.getValue(route))
            }
        }
        return checkNotNull(bounds)
    }

    /** The bars already stand above the system's bar: a second gap would take 48 dp from the screen. */
    @Test
    fun `The footer stands directly on the bars, with and without a system bar`() = footerButtons.keys.forEach { route ->
        val barsTop = 640.dp - 104.dp
        val plain = boundsWith(TestSystemBars.None, height = 640, route)
        assertTrue(plain.bottom in (barsTop - 16.dp)..barsTop, "$route ends at ${plain.bottom}, the bars start at $barsTop")
        assertEquals(plain, boundsWith(TestSystemBars(bottom = 48), height = 688, route), "$route")
    }

    /** The three lists with their buttons, and all students. */
    @Test
    fun `A floating button and the end of a list stand above the bars`() = listOf(
        Triple(360, 640, TestSystemBars.UprightThreeButtons) to 640 - 48 - 104,
        Triple(640, 360, TestSystemBars.SidewaysGestures) to 360 - 24,
        Triple(360, 400, TestSystemBars.None) to 400,
    ).forEach { (window, contentBottom) ->
        val (width, height, systemBars) = window
        // Enough students to fill every window.
        val names = Array(20) { "Student $it" }
        NavTestApp(EvaluationTestWorld(*names).modules, systemBars).walk(width, height) {
            go { selectTab(Destinations.RubricsAndClasses) }
            mapOf(
                RubricPart.Evaluations to "New evaluation",
                RubricPart.Rubrics to "New rubric",
                RubricPart.Classes to "New class",
            ).forEach { (part, name) ->
                go { selectPart(part) }
                val button = footerBounds(name)
                assertTrue(contentBottom.dp - button.bottom in 8.dp..16.dp, "$name in $window: $button, content ends at $contentBottom")
            }
            go { open(AllStudentsRoute) }
            val students = test.onNode(hasScrollToIndexAction()).getUnclippedBoundsInRoot()
            assertEquals(contentBottom.dp, students.bottom, "all students in $window")
            assertLit(RubricPart.Classes)
        }
    }

    @Test
    fun `The open keyboard covers both bars and the footer stands on it`() = footerButtons.keys.forEach { route ->
        val onBars = boundsWith(TestSystemBars.None, height = 640, route)
        val onKeyboard = boundsWith(TestSystemBars.UprightThreeButtons, height = 640, route, keyboardHeight = 300)
        assertEquals(640.dp - 104.dp - onBars.bottom, 640.dp - 300.dp - onKeyboard.bottom, "$route")
    }

    /** The keyboard measured on an emulator, with the strips above and below its keys. */
    @Test
    fun `Sideways the keyboard leaves the room to the field`() = listOf(1f, 2f).forEach { fontScale ->
        mapOf(
            CreateRubricRoute to listOf("Step 1 of 5", "Next"),
            // At 200 % its buttons are the last item of the list.
            EditRubricRoute(RUBRIC_ID) to listOf("Editing rubric", "Use for evaluation").take(if (fontScale == 1f) 2 else 1),
            ClassRoute(CLASS_ID) to listOf("Editing class", "Add students"),
            AllStudentsRoute to listOf("All students"),
        ).forEach { (route, fixedParts) ->
            val app = NavTestApp(world.modules, TestSystemBars.SidewaysThreeButtons)
            app.walk(widthDp = 640, heightDp = 360, fontScale) {
                show(route)
                val field = test.onAllNodes(hasSetTextAction()).onFirst()
                tap(field.performScrollTo())
                assertEquals(fixedParts, fixedParts.filter { hasPart(it) }, "$route at $fontScale")

                slideKeyboard(app, height = 235)
                val focused = test.onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode()
                assertEquals(focused.size.height.toFloat(), focused.boundsInRoot.height, "$route at $fontScale")
                assertTrue(focused.boundsInRoot.bottom <= 360 - 235, "$route at $fontScale: ${focused.boundsInRoot}")
                assertEquals(emptyList(), fixedParts.filter { hasPart(it) }, "$route at $fontScale")

                slideKeyboard(app, height = 0)
                assertEquals(fixedParts, fixedParts.filter { hasPart(it) }, "$route at $fontScale")
            }
        }
    }

    private fun PathSteps.hasPart(text: String) = test.onAllNodes(
        (hasText(text, substring = true) or hasContentDescription(text, substring = true)) and !isSelectable(),
    ).fetchSemanticsNodes().isNotEmpty()

    private fun PathSteps.slideKeyboard(app: NavTestApp, height: Int) {
        while (app.keyboardHeight != height) {
            app.keyboardHeight = (app.keyboardHeight + if (app.keyboardHeight < height) 17 else -17).coerceIn(0, 235)
            test.mainClock.advanceTimeByFrame()
            assertEquals(1, test.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size, "at ${app.keyboardHeight} dp")
        }
        // Longer than the wait for a keyboard that stands still.
        test.mainClock.advanceTimeBy(1_000)
        test.waitForIdle()
    }

    @Test
    fun `A message stands above the bars on every screen`() {
        val screens = footerButtons.keys + EvaluationRoute(EVALUATION_ID) + GradeStudentRoute(EVALUATION_ID, "Anna") + AllStudentsRoute
        listOf(
            Triple(360, 640, TestSystemBars.UprightThreeButtons) to 640 - 48 - 104,
            Triple(800, 360, TestSystemBars.SidewaysGestures) to 360 - 24,
            Triple(1280, 800, TestSystemBars.None) to 800,
        ).forEach { (window, contentBottom) ->
            val (width, height, systemBars) = window
            NavTestApp(world.modules, systemBars).walk(width, height) {
                go { selectTab(Destinations.RubricsAndClasses) }
                val lists = RubricPart.entries.map<_, PathSteps.() -> Unit> { part -> { go { selectPart(part) } } }
                (lists + screens.map { route -> { show(route) } }).forEach { showScreen ->
                    showScreen()
                    val message = CoroutineScope(Dispatchers.Main).launch { world.snackbarHostState.showSnackbar(MESSAGE) }
                    test.mainClock.advanceTimeBy(500)
                    val bounds = test.onNodeWithText(MESSAGE).getUnclippedBoundsInRoot()
                    assertTrue(bounds.bottom < contentBottom.dp, "${state.stackOf(state.part)} in $window: $bounds")
                    message.cancel()
                    test.waitForIdle()
                }
            }
        }
    }

    /**
     * The system's icons are light in the whole window while such a title is shown, so the strip under them has its colour
     * over the rails too. Below it the main rail stays neutral.
     */
    @Test
    fun `The colour of the title fills the status bar from edge to edge and nothing else of the main rail`() = listOf(
        Triple(800, 360, TestSystemBars.SidewaysThreeButtons),
        Triple(800, 360, TestSystemBars.SidewaysThreeButtonsLeft),
        Triple(800, 360, TestSystemBars.SidewaysGestures),
        // Tablets, upright and wide: one rail.
        Triple(700, 900, TestSystemBars(top = 24)),
        Triple(1280, 800, TestSystemBars(top = 24)),
    ).forEach { (width, height, systemBars) ->
        listOf(CreateRubricRoute, EditRubricRoute(RUBRIC_ID), ClassRoute(CLASS_ID)).forEach { route ->
            NavTestApp(world.modules, systemBars).walk(width, height) {
                val hasTwoRails = height < 480
                val mainRailEnd = systemBars.left + if (hasTwoRails) 60 else 80
                go { selectTab(Destinations.RubricsAndClasses) }
                go { selectPart(checkNotNull(partOf(route))) }
                val neutral = screenshot()[2, STATUS_BAR]
                assertNotEquals(ACCENT, neutral)

                show(route)
                val pixels = screenshot()
                (0 until width).forEach { x -> assertEquals(ACCENT, pixels[x, STATUS_BAR], "$route, $systemBars, at $x") }
                (0 until mainRailEnd - 1).forEach { x ->
                    assertEquals(neutral, pixels[x, systemBars.top], "$route, $systemBars: main rail below the strip at $x")
                }
                if (hasTwoRails) assertEquals(ACCENT, pixels[mainRailEnd + 2, height - 10], "$route, $systemBars: rail of the parts")

                go { selectTab(Destinations.GradeScaleCalculator) }
                assertEquals(neutral, screenshot()[2, STATUS_BAR], "$route, $systemBars: hidden")
                go { selectTab(Destinations.RubricsAndClasses) }
                go { close(route) }
                assertEquals(neutral, screenshot()[2, STATUS_BAR], "$route, $systemBars: closed")
            }
        }
    }

    /** A desktop window, and a phone's rail that starts at the very top. */
    @Test
    fun `Without a status bar there is no strip`() = listOf(1280 to 800, 800 to 360).forEach { (width, height) ->
        NavTestApp(world.modules).walk(width, height) {
            show(EditRubricRoute(RUBRIC_ID))
            assertNotEquals(ACCENT, screenshot()[2, 0], "$width x $height")
        }
    }

    /** The class in a pane has its title below the title of the list, so nothing dark lies under the status bar. */
    @Test
    fun `The class in the pane of a wide window leaves the strip neutral`() =
        NavTestApp(world.modules, TestSystemBars(top = 24)).walk(widthDp = 1280, heightDp = 800) {
            go { selectTab(Destinations.RubricsAndClasses) }
            val neutral = screenshot()[2, STATUS_BAR]
            go { selectPart(RubricPart.Classes) }
            assertTrue(test.onAllNodes(hasText("Editing class", substring = true)).fetchSemanticsNodes().isNotEmpty())
            assertEquals(neutral, screenshot()[2, STATUS_BAR])
        }

    private fun PathSteps.screenshot(): PixelMap = test.onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap()

    private companion object {
        const val MESSAGE = "Couldn't save"

        /** A row of pixels inside it. */
        const val STATUS_BAR = 4
        val ACCENT = Color(0xFF006A60)
    }
}
