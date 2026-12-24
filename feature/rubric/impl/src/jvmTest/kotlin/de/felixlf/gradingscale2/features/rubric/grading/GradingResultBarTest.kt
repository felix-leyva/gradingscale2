package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Percent and grade get smaller only where a second row would take room from the criteria (issue #68, AC-4). */
@OptIn(ExperimentalTestApi::class)
class GradingResultBarTest {
    @Test
    fun `A narrow phone shrinks only what does not fit`() {
        assertEquals(Bar(percentSize = 22f, gradeSize = 45f, rows = 1), bar(width = 360, percent = "87.7", grade = "2"))
        listOf(360, 389).forEach { width ->
            assertEquals(Bar(percentSize = 16f, gradeSize = 45f, rows = 1), bar(width, grade = "15"), "at $width dp")
            assertEquals(Bar(percentSize = 16f, gradeSize = 28f, rows = 1), bar(width, grade = "G2+"), "at $width dp")
        }
    }

    @Test
    fun `From 390 dp the full size of a usual grade fits on one row`() = listOf(390, 411, 700).forEach { width ->
        listOf("2", "15").forEach { grade ->
            assertEquals(Bar(percentSize = 22f, gradeSize = 45f, rows = 1), bar(width, grade = grade), "$grade at $width dp")
        }
    }

    /** A window of 700 dp has the rail beside the bar. */
    @Test
    fun `The width beside the navigation counts, not the window`() {
        assertEquals(16f, bar(width = 700, grade = "15", contentWidth = 389.dp).percentSize)
        assertEquals(22f, bar(width = 700, grade = "15", contentWidth = 390.dp).percentSize)
        assertEquals(14f, bar(width = 700, grade = LONGEST_NAME, contentWidth = 411.dp).gradeSize)
        assertEquals(45f, bar(width = 839, grade = LONGEST_NAME, contentWidth = 839.dp).gradeSize)
    }

    @Test
    fun `An own grade name is big where it fits and small where it does not`() {
        assertEquals(45f, bar(width = 411, grade = "Very good").gradeSize)
        assertEquals(45f, bar(width = 839, grade = LONGEST_NAME).gradeSize)
        assertEquals(14f, bar(width = 411, grade = LONGEST_NAME).gradeSize)
        assertEquals(14f, bar(width = 390, grade = "Very good", fontScale = 1.29f).gradeSize)
    }

    @Test
    fun `No grade is ever cut`() {
        val cut = listOf(1f, 1.1f, 1.29f).flatMap { fontScale ->
            (360..840 step 10).flatMap { width ->
                listOf("G2+", "Very good", "Outstanding", LONGEST_NAME)
                    .filter { bar(width, grade = it, fontScale = fontScale).isGradeCut }
                    .map { "$it at $width dp, $fontScale" }
            }
        }
        assertTrue(cut.isEmpty(), "Cut: $cut")
    }

    private data class Bar(val percentSize: Float, val gradeSize: Float, val rows: Int, val isGradeCut: Boolean = false)

    private fun bar(
        width: Int,
        percent: String = "88.88",
        grade: String,
        fontScale: Float = 1f,
        contentWidth: Dp = Dp.Unspecified,
    ): Bar {
        var bar: Bar? = null
        runDesktopComposeUiTest(width = width, height = 300) {
            val result = checkNotNull(GradingPreviewData.anna.result).copy(percentText = percent, gradeBadgeText = grade)
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale), LocalContentWidth provides contentWidth) {
                    AppTheme { GradingResultBar(result, GradingSaveStatus.Saved, onOpen = {}) }
                }
            }
            val gradeLayout = layoutOf(grade)
            val labelsBottom = onNodeWithText("See calculation", useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
            val percentTop = onNodeWithText("$percent%", useUnmergedTree = true).getUnclippedBoundsInRoot().top
            bar = Bar(
                percentSize = layoutOf("$percent%").layoutInput.style.fontSize.value,
                gradeSize = gradeLayout.layoutInput.style.fontSize.value,
                rows = if (percentTop < labelsBottom) 1 else 2,
                isGradeCut = gradeLayout.isCut(),
            )
        }
        return checkNotNull(bar)
    }

    private fun ComposeUiTest.layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    /** Not hasVisualOverflow: it also says yes when only the line height is a pixel lower than the big digits. */
    private fun TextLayoutResult.isCut(): Boolean =
        multiParagraph.didExceedMaxLines || lineCount == 1 && size.width < floor(multiParagraph.maxIntrinsicWidth)

    private companion object {
        const val LONGEST_NAME = "Outstanding-with-distinction"
    }
}
