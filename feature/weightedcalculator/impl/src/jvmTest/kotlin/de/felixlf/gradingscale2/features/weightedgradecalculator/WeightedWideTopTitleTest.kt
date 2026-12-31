package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedWideTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.weightedCalculatorPreviewState
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #416: beside the list pane the buttons left the title a few letters of width with large text. */
@OptIn(ExperimentalTestApi::class)
class WeightedWideTopTitleTest {
    private data class Language(val tag: String, val title: String, val addGrade: String)

    private val languages = listOf(
        Language("en", "Weighted Calculator", "Add Grade"),
        Language("es", "Calculadora ponderada", "Añadir nota"),
        Language("de", "Gewichteter Rechner", "Note hinzufügen"),
    )

    @Test
    fun `the title breaks inside a word only when the word is wider than the pane`() {
        val problems = mutableListOf<String>()
        forEach(widths = listOf(PANE_DP, WIDE_DP), fontScales = listOf(1f, 1.3f, 2f)) { case, paneWidth, language ->
            val title = text(language.title)
            val longestWord = title.layout.multiParagraph.intrinsics.minIntrinsicWidth
            val wordIsWiderThanPane = longestWord > paneWidth && title.node.size.width == paneWidth
            if (title.splitsWord && !wordIsWiderThanPane) problems += "$case: the title is broken inside a word"
            if (text(scaleName).splitsWord) problems += "$case: the scale name is broken inside a word"
        }

        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the result stands below the title and the buttons`() {
        val problems = mutableListOf<String>()
        forEach(widths = listOf(PANE_DP, WIDE_DP), fontScales = listOf(1f, 1.3f, 2f)) { case, paneWidth, language ->
            val title = text(language.title).node.boundsInRoot
            val name = text(scaleName).node.boundsInRoot
            val button = addButton(language)
            val headerTexts = setOf(language.title, scaleName, language.addGrade)
            val result = texts().filterNot { it.text in headerTexts }.map { it.node.boundsInRoot }
            val headerBottom = maxOf(name.bottom, button.bottom)

            if (title.overlaps(button) || name.overlaps(button)) problems += "$case: the button covers the title"
            if (button.width <= 0f || button.right > paneWidth) problems += "$case: the button leaves the pane"
            if (result.isEmpty() || result.minOf { it.top } < headerBottom) problems += "$case: no result below"
        }

        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the buttons stay beside the title where it fits`() {
        forEach(widths = listOf(PANE_DP, WIDE_DP), fontScales = listOf(1f, 1.3f)) { case, paneWidth, language ->
            if (case in wordsTooWideForBeside) return@forEach
            val title = text(language.title).node.boundsInRoot
            val button = addButton(language)

            assertTrue(button.left >= title.right && button.top < text(scaleName).node.boundsInRoot.bottom, case)
            assertEquals(paneWidth.toFloat(), button.right, case)
        }
    }

    @Test
    fun `a title word wider than the pane takes the whole pane`() {
        forEach(widths = listOf(NARROW_DP), fontScales = listOf(2f)) { case, paneWidth, language ->
            val title = text(language.title)

            assertEquals(paneWidth, title.node.size.width, case)
            assertTrue(addButton(language).top >= title.node.boundsInRoot.bottom, case)
        }
    }

    /** On the pane, what the buttons leave is narrower than these titles' longest word. */
    private val wordsTooWideForBeside = setOf("de 536 dp 100 %", "de 536 dp 130 %", "es 536 dp 130 %")

    private val scaleName = weightedCalculatorPreviewState().selectedGradeScale!!.gradeScaleName

    private fun forEach(
        widths: List<Int>,
        fontScales: List<Float>,
        check: ComposeUiTest.(case: String, paneWidth: Int, language: Language) -> Unit,
    ) {
        val before = Locale.getDefault()
        try {
            languages.forEach { language ->
                Locale.setDefault(Locale.forLanguageTag(language.tag))
                widths.forEach { widthDp ->
                    fontScales.forEach { fontScale ->
                        // At density 1 these are px.
                        val paneWidth = widthDp - MARGINS_DP
                        runComposeUiTest {
                            setContent {
                                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                                    AppTheme {
                                        Box(Modifier.width(paneWidth.dp)) {
                                            WeightedWideTop(weightedCalculatorPreviewState(), {}, {})
                                        }
                                    }
                                }
                            }
                            waitForIdle()
                            check("${language.tag} $widthDp dp ${(fontScale * 100).toInt()} %", paneWidth, language)
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    private fun ComposeUiTest.addButton(language: Language): Rect =
        onNode(hasText(language.addGrade) and hasClickAction()).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.text(text: String): HeaderText = texts().single { it.text == text }

    private fun ComposeUiTest.texts(): List<HeaderText> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
                // A text that got no width at all has no layout.
                layouts.singleOrNull()?.let { HeaderText(node, it) }
            }

    private class HeaderText(val node: SemanticsNode, val layout: TextLayoutResult) {
        val text: String = layout.layoutInput.text.text

        val splitsWord: Boolean = (0 until layout.lineCount - 1).any { line ->
            val end = layout.getLineEnd(line)
            end in 1 until text.length && !text[end - 1].isWhitespace() && text[end - 1] != '-' && !text[end].isWhitespace()
        }
    }

    private companion object {
        /** Beside the list pane of a half-folded tablet. */
        const val PANE_DP = 536
        const val WIDE_DP = 800

        /** Narrower than any pane the app has, so that a word does not fit at all. */
        const val NARROW_DP = 300

        /** The grid leaves 24 dp on each side. */
        const val MARGINS_DP = 48
    }
}
