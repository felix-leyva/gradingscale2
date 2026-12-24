package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import kotlin.test.Test
import kotlin.test.assertEquals

/** The name is measured before the layout, so both must round to pixels alike; whole densities hide a difference. */
@OptIn(ExperimentalTestApi::class)
class GradingNameFitTest {
    @Test
    fun `The header lays out the text that was measured at density 2,625`() = assertLaidOutAsMeasured(density = 2.625f)

    @Test
    fun `The header lays out the text that was measured at density 3,375`() = assertLaidOutAsMeasured(density = 3.375f)

    private fun assertLaidOutAsMeasured(density: Float) = runDesktopComposeUiTest(width = 1_600, height = 1_600) {
        var name by mutableStateOf(NAMES.first())
        var widthPx by mutableIntStateOf(0)
        var fit = GradingNameFit.Normal
        var measured: TextLayoutResult? = null
        var fitsInSmallLetters = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                val width = with(LocalDensity.current) { widthPx.toDp() }
                CompositionLocalProvider(LocalContentWidth provides width) {
                    AppTheme {
                        fit = gradingNameFit(name)
                        measured = measureName(name, fit.fontSize, gradingNameWidth())
                        fitsInSmallLetters = measureName(name, GradingNameFit.WideWord.fontSize, gradingNameWidth()).fitsWords()
                        Box(Modifier.width(width)) {
                            GradingPhoneHeader(uiState = GradingPreviewData.lena.copy(studentName = name), onCommand = {}, onBack = {})
                        }
                    }
                }
            }
        }
        val faults = NAMES.flatMap { nextName ->
            name = nextName
            ((320 * density).toInt()..(400 * density).toInt()).mapNotNull { nextWidth ->
                widthPx = nextWidth
                waitForIdle()
                val layout = layoutOf(nextName)
                // In the normal case the header chooses the size itself, so only the place of the buttons can be compared.
                val hasMeasuredLines = fit == GradingNameFit.Normal || layout.lineCount == measured?.lineCount
                val isRowAsMeasured = areButtonsBeside(nextName) == fitsInSmallLetters
                val isRight = hasMeasuredLines && isRowAsMeasured && layout.splitsNoWord()
                if (isRight) null else "$nextName at $nextWidth px, $fit: ${layout.lines()}"
            }
        }
        assertEquals(emptyList(), faults)
    }

    private fun ComposeUiTest.areButtonsBeside(name: String): Boolean {
        val nameBottom = onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom
        return onNodeWithContentDescription("Next student").fetchSemanticsNode().boundsInRoot.top < nameBottom
    }

    private fun ComposeUiTest.layoutOf(name: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun TextLayoutResult.lines(): List<String> =
        (0 until lineCount).map { layoutInput.text.substring(getLineStart(it), getLineEnd(it)) }

    private fun TextLayoutResult.splitsNoWord(): Boolean = lines().dropLast(1).all { it.endsWith(' ') || it.endsWith('-') }

    private companion object {
        val NAMES = listOf(
            "Christopher Weissmann",
            "Anna Konstantinopoulos",
            "Anna Papadimitrakopoulou",
            "Konstantinopoulos-Schwarzenberger Maximiliane",
            "Maximiliane Alexandra Hohenstein-Liebenfels Weissenburg Von Und Zu Hohenlohe",
        )
    }
}
