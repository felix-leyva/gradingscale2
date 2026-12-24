package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What header and result leave for the criteria on the smallest phones (issue #68, AC-4). Never lower a minimum. */
@OptIn(ExperimentalTestApi::class)
class GradingViewportTest {
    @Test
    fun `Upright at 200 percent text`() = assertRoom(GradingTestWindow.Upright, fontScale = 2f, minRoom = 280.dp, maxBars = 184.dp)

    @Test
    fun `Upright at 130 percent text`() = assertRoom(GradingTestWindow.Upright, fontScale = 1.3f, minRoom = 280.dp, maxBars = 184.dp)

    @Test
    fun `Upright at 149 percent text`() = assertRoom(GradingTestWindow.Upright, fontScale = 1.49f, minRoom = 280.dp, maxBars = 184.dp)

    @Test
    fun `On its side with gestures at 200 percent text`() =
        assertRoom(GradingTestWindow.SidewaysGestures, fontScale = 2f, minRoom = 160.dp, maxBars = 152.dp)

    @Test
    fun `On its side with three buttons at 200 percent text`() =
        assertRoom(GradingTestWindow.SidewaysThreeButtons, fontScale = 2f, minRoom = 160.dp, maxBars = 152.dp)

    @Test
    fun `Upright at 100 percent text`() = assertRoom(GradingTestWindow.UprightWider, fontScale = 1f, minRoom = 280.dp, maxBars = 184.dp)

    @Test
    fun `At 100 percent text the header and the result keep their size`() {
        val room = measure(GradingTestWindow.UprightWider, fontScale = 1f, uiState = GradingPreviewData.lena)

        assertEquals(65.dp, room.header)
        assertEquals(76.dp, room.result)
    }

    /** On four lines, with and without a word that is wider than the title in full size, and a short name with one. */
    @Test
    fun `Names that would take too much room at 100 percent text`() = listOf(
        VERY_LONG_NAME,
        VERY_LONG_NAME_SHORT_WORDS,
        WIDE_WORD_NAME,
    ).forEach { name ->
        listOf(GradingPreviewData.lena, final).forEach { state ->
            val room = measure(GradingTestWindow.UprightWider, fontScale = 1f, uiState = state.copy(studentName = name))
            val minRoom = 280.dp + PHONE_FONTS_EXTRA
            assertTrue(room.criteria >= minRoom, "$name: ${room.criteria} left for the criteria, needs $minRoom")
        }
    }

    @Test
    fun `A name gets smaller letters only when it needs them and it is never cut`() = mapOf(
        "Christopher Weissmann" to 28f,
        LONGEST_NAME to 18f,
        VERY_LONG_NAME to 15f,
        VERY_LONG_NAME_SHORT_WORDS to 15f,
    ).forEach { (name, lineHeight) ->
        runDesktopComposeUiTest(width = 360, height = 640) {
            setContent { GradingTestWindow.UprightWider.Screen(uiState = final.copy(studentName = name), fontScale = 1f) }
            val layout = layoutOf(name)
            assertEquals(lineHeight, layout.getLineBottom(1) - layout.getLineBottom(0), name)
            assertWhole(name, layout)
        }
    }

    @Test
    fun `Previous and Next leave the row of the name only for a word that is too wide in small letters too`() = listOf(
        Triple("Christopher Weissmann", 22.sp, true),
        Triple(WIDE_WORD_NAME, 14.sp, true),
        Triple("Anna Konstantinopoulosschwarzenberger", 22.sp, false),
    ).forEach { (name, fontSize, isBeside) ->
        runDesktopComposeUiTest(width = 360, height = 640) {
            setContent { GradingTestWindow.UprightWider.Screen(uiState = final.copy(studentName = name), fontScale = 1f) }
            val nameBottom = onNodeWithText(name, useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
            val nextTop = onNodeWithContentDescription("Next student").getUnclippedBoundsInRoot().top
            assertEquals(isBeside, nextTop < nameBottom, name)
            assertEquals(fontSize, layoutOf(name).layoutInput.style.fontSize, name)
            assertWhole(name, layoutOf(name))
        }
    }

    /** Not hasVisualOverflow: it is also true for a text on one line that is narrower than its space. */
    private fun assertWhole(name: String, layout: TextLayoutResult) {
        assertEquals(name.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true), name)
        assertFalse(layout.didOverflowHeight, name)
        repeat(layout.lineCount) { line -> assertTrue(layout.getLineRight(line) <= layout.size.width, "$name, line $line") }
    }

    private fun ComposeUiTest.layoutOf(name: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun assertRoom(window: GradingTestWindow, fontScale: Float, minRoom: Dp, maxBars: Dp) = hardestStates.forEach { (name, state) ->
        val room = measure(window, fontScale, state)
        assertTrue(room.criteria >= minRoom, "$name: ${room.criteria} left for the criteria, needs $minRoom")
        assertTrue(room.header + room.result <= maxBars, "$name: header ${room.header} + result ${room.result}, may take $maxBars")
    }

    private fun measure(window: GradingTestWindow, fontScale: Float, uiState: GradeStudentUIState): Room {
        var room: Room? = null
        runDesktopComposeUiTest(width = window.windowWidth, height = window.windowHeight) {
            setContent { window.Screen(uiState = uiState, fontScale = fontScale) }
            val list = onNode(hasScrollAction()).getUnclippedBoundsInRoot()
            room = Room(header = list.top, criteria = list.height, result = window.contentHeight.dp - list.bottom)
        }
        return checkNotNull(room)
    }

    private data class Room(val header: Dp, val criteria: Dp, val result: Dp)

    private companion object {
        val final = GradingPreviewData.anna
        val hardestStates: Map<String, GradeStudentUIState> = mapOf(
            "short name" to final,
            "name on two lines" to final.copy(studentName = "Christopher Weissmann"),
            "longest name" to final.copy(studentName = LONGEST_NAME),
            "longest name, not saved" to final.copy(studentName = LONGEST_NAME, saveStatus = GradingSaveStatus.Failed),
            "longest name, provisional" to GradingPreviewData.lena.copy(studentName = LONGEST_NAME),
            "longest name, final, 100 %, 15" to final.withResult(percentText = "100", gradeBadgeText = "15"),
            "longest name, final, 88.88 %, 15" to final.withResult(percentText = "88.88", gradeBadgeText = "15"),
            "longest name, final, 88.88 %, G2+" to final.withResult(percentText = "88.88", gradeBadgeText = "G2+"),
            "longest name, final, 100 %, G2+" to final.withResult(percentText = "100", gradeBadgeText = "G2+"),
            "longest name, final, 88.88 %, own grade name" to
                final.withResult(percentText = "88.88", gradeBadgeText = "Outstanding-with-distinction"),
        )

        private fun GradeStudentUIState.withResult(percentText: String, gradeBadgeText: String) = copy(
            studentName = LONGEST_NAME,
            result = result?.copy(isFinal = true, percentText = percentText, gradeBadgeText = gradeBadgeText),
        )

        const val LONGEST_NAME = "Maximilian Alexander von Hohenstein-Liebenfels"
        const val WIDE_WORD_NAME = "Anna Konstantinopoulos"
        const val VERY_LONG_NAME = "Maximiliane Konstantinopoulos-Schwarzenberger Von Und Zu Hohenlohe"
        const val VERY_LONG_NAME_SHORT_WORDS = "Maximiliane Alexandra Hohenstein-Liebenfels Weissenburg Von Und Zu Hohenlohe"

        /** Header and result need this much more with the phone's fonts (measured with Roboto and Noto Serif: higher lines). */
        val PHONE_FONTS_EXTRA = 16.dp
    }
}
