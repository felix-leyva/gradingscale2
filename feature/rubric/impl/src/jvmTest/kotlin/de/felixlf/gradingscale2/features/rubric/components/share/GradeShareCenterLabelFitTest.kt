package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The hole does not grow with the text, so the real chart is checked at every size it is shown in. */
@OptIn(ExperimentalTestApi::class)
class GradeShareCenterLabelFitTest {
    @Test
    fun `The default label is complete and inside the hole`() =
        assertFits(GradeSharePreviewData.oralExam, selectedId = null, texts = listOf("Final grade", "100\u00A0%", "3 main criteria"))

    @Test
    fun `The default label is complete with a two digit count`() =
        assertFits(namedMains(List(12) { "Main $it" }), selectedId = null, texts = listOf("Final grade", "100\u00A0%", "12 main criteria"))

    @Test
    fun `A selected name wraps between its words`() =
        assertFits(GradeSharePreviewData.oralExam, selectedId = "structure", texts = listOf("Sentence structure", "10\u00A0%"))

    @Test
    fun `A long word gets smaller instead of being split`() =
        assertFits(namedMains(listOf("Range", "Pronunciation")), selectedId = "1", texts = listOf("Pronunciation", "50\u00A0%"))

    @Test
    fun `A name that is too long at the smallest size ends with an ellipsis and keeps its share`() {
        val name = "Pronunciation and intonation of difficult loanwords in spontaneous conversation"
        forEachSizeAndFont(namedMains(listOf("Range", name)), selectedId = "1") { case, labels ->
            assertEquals(listOf(name, "50\u00A0%"), labels.map { it.text }, case)
            assertTrue(labels.first().layout.hasVisualOverflow, "$case: the name is expected to be too long")
            assertTrue(labels.all { it.isInsideHole }, "$case: outside the hole")
            assertEquals(emptyList(), labels.drop(1).mapNotNull { it.cutText() }, case)
        }
    }

    private fun assertFits(breakdown: GradeShareBreakdown, selectedId: String?, texts: List<String>) =
        forEachSizeAndFont(breakdown, selectedId) { case, labels ->
            assertEquals(texts, labels.map { it.text }, case)
            assertEquals(emptyList(), labels.mapNotNull { it.cutText() }, "$case: cut")
            assertEquals(emptyList(), labels.filterNot { it.isInsideHole }.map { it.text }, "$case: outside the hole")
        }

    private fun forEachSizeAndFont(
        breakdown: GradeShareBreakdown,
        selectedId: String?,
        check: (case: String, labels: List<CenterText>) -> Unit,
    ) = runDesktopComposeUiTest(width = 800, height = 800) {
        var chartSize by mutableStateOf(CHART_SIZES.first())
        var fontScale by mutableStateOf(FONT_SCALES.first())
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(DENSITY, fontScale)) {
                AppTheme {
                    GradeSharePieChart(
                        breakdown = breakdown,
                        selection = GradeShareSelection.resolve(breakdown, selectedId),
                        gapColor = Color.White,
                        chartSize = chartSize,
                    )
                }
            }
        }
        CHART_SIZES.forEach { nextSize ->
            FONT_SCALES.forEach { nextScale ->
                chartSize = nextSize
                fontScale = nextScale
                waitForIdle()
                check("$nextSize at font $nextScale", centerTexts(nextSize))
            }
        }
    }

    private fun ComposeUiTest.centerTexts(chartSize: Dp): List<CenterText> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                CenterText(layout = layouts.single(), position = node.positionInRoot, chartSizePx = chartSize.value * DENSITY)
            }

    private class CenterText(val layout: TextLayoutResult, position: Offset, chartSizePx: Float) {
        val text: String = layout.layoutInput.text.text

        private val chartCenter = Offset(chartSizePx / 2, chartSizePx / 2)

        val isInsideHole: Boolean = (0 until layout.lineCount)
            .flatMap { line ->
                listOf(layout.getLineLeft(line), layout.getLineRight(line)).flatMap { x ->
                    listOf(layout.getLineTop(line), layout.getLineBottom(line)).map { y -> position + Offset(x, y) }
                }
            }
            .all { corner -> (corner - chartCenter).getDistance() <= chartSizePx / 2 * GradeShareRings.HOLE_FRACTION }

        /** What is wrong with the text, or null when all of it is shown and no word is split. */
        fun cutText(): String? {
            val lineEnds = (0 until layout.lineCount).map { line -> layout.getLineEnd(line, visibleEnd = true) }
            val isCut = layout.didOverflowHeight || layout.isLineEllipsized(layout.lineCount - 1) || lineEnds.last() < text.length
            val splitsWord = lineEnds.dropLast(1).any { end -> text[end] != ' ' }
            return text.takeIf { isCut || splitsWord }
        }
    }

    private companion object {
        const val DENSITY = 2.625f

        /** The panel's default size, the sheet, the dialog and the wizard's review. */
        val CHART_SIZES = listOf(160.dp, 200.dp, 240.dp, 248.dp)
        val FONT_SCALES = listOf(1f, 1.3f, 2f)

        fun namedMains(names: List<String>): GradeShareBreakdown = GradeShareCalculator.breakdown(
            names.mapIndexed { index, name -> Criterion(id = "$index", name = name, weight = 1.0 / names.size) }.toPersistentList(),
        )
    }
}
