package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A 294 dp card is one of the two on a 10" tablet held upright, where large text broke the points apart (#289). */
@OptIn(ExperimentalTestApi::class)
class HeroResultCardTest {
    @Test
    fun percentageAndPoints_stayOnOneLine_onATabletCard() = listOf(1f, 1.3f, 1.5f, 2f).forEach { fontScale ->
        runCard(width = 294.dp, fontScale = fontScale) {
            listOf(PERCENTAGE, POINTS).forEach { text -> assertEquals(1, layoutOf(text).lineCount, "$text at $fontScale") }
        }
    }

    @Test
    fun theTextsStandBesideTheBadge_whileTheyFit() = runCard(width = 294.dp, fontScale = 1f) {
        assertTrue(bounds(GRADE).right < bounds(PERCENTAGE).left)
        assertEquals(bounds(PERCENTAGE).left, bounds(POINTS).left)
    }

    @Test
    fun theTextsGoBelowTheBadge_whenTheyDoNotFitBesideIt() = runCard(width = 294.dp, fontScale = 1.5f) {
        assertTrue(bounds(GRADE).bottom <= bounds(PERCENTAGE).top)
        assertTrue(bounds(PERCENTAGE).bottom <= bounds(POINTS).top)
    }

    private fun runCard(width: Dp, fontScale: Float, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                AppTheme {
                    HeroResultCard(
                        selectedGradeScaleName = "Letter grades",
                        gradeName = GRADE,
                        percentageFormattedWithSymbol = PERCENTAGE,
                        earnedPointsString = "10",
                        totalPointsString = "10",
                        hasGradeResult = true,
                        currentPercentageVal = 1.0,
                        canDecrementPoints = true,
                        canIncrementPoints = true,
                        onDecrementOne = {},
                        onDecrementHalf = {},
                        onIncrementHalf = {},
                        onIncrementOne = {},
                        modifier = Modifier.width(width),
                    )
                }
            }
        }
        check()
    }

    private fun ComposeUiTest.bounds(text: String) = onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun ComposeUiTest.layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private companion object {
        const val GRADE = "A"
        const val PERCENTAGE = "100%"
        const val POINTS = "10 / 10 Points"
    }
}
