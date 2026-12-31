package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A narrow card moves the buttons to a new line instead of squeezing the last one (#250). */
@OptIn(ExperimentalTestApi::class)
class QuickAdjustSteppersTest {
    @Test
    fun labels_stayOnOneLine_whenTheCardIsNarrow() = assertOneLineLabels(width = 300.dp, fontScale = 1f)

    @Test
    fun labels_stayOnOneLine_withALargeFontOnASmallPhone() = assertOneLineLabels(width = 260.dp, fontScale = 2f)

    @Test
    fun labels_stayOnOneLine_whenTheCardIsWide() = assertOneLineLabels(width = 600.dp, fontScale = 1f)

    /** The inside of a card on a 10" tablet held upright, where the four buttons do not fit on one line (#289). */
    @Test
    fun noButtonIsAlone_onItsLine() = listOf(1f, 1.3f, 1.5f, 2f).forEach { fontScale ->
        runSteppers(width = 254.dp, fontScale = fontScale) {
            assertEquals(labelBounds("-1.0").top, labelBounds("-0.5").top, "minus pair at $fontScale")
            assertEquals(labelBounds("+0.5").top, labelBounds("+1.0").top, "plus pair at $fontScale")
        }
    }

    /** A button beside the label, with its other half under it, is harder to read than all of them below it. */
    @Test
    fun buttonsStartBelowTheLabel_whenTheyNeedTwoLines() = runSteppers(width = 254.dp, fontScale = 1f) {
        assertTrue(labelBounds("Quick Adjust").bottom <= labelBounds("-1.0").top)
    }

    @Test
    fun allButtonsShareOneLine_whenTheCardIsWide() = runSteppers(width = 600.dp, fontScale = 1f) {
        val top = labelBounds("-1.0").top
        listOf("-0.5", "+0.5", "+1.0").forEach { label -> assertEquals(top, labelBounds(label).top, "line of $label") }
    }

    private fun assertOneLineLabels(width: Dp, fontScale: Float) = runSteppers(width, fontScale) {
        val oneLine = labelBounds("-1.0").height
        listOf("-0.5", "+0.5", "+1.0").forEach { label ->
            assertEquals(oneLine, labelBounds(label).height, "height of $label")
            assertTrue(labelBounds(label).right <= width, "$label is inside the card")
        }
    }

    private fun runSteppers(width: Dp, fontScale: Float, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                AppTheme {
                    QuickAdjustSteppers(
                        canDecrement = true,
                        canIncrement = true,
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

    private fun SemanticsNodeInteractionsProvider.labelBounds(label: String) =
        onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
}
