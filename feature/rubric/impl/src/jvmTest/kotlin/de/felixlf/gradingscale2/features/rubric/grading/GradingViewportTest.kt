package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import kotlin.test.Test
import kotlin.test.assertEquals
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
    }
}
