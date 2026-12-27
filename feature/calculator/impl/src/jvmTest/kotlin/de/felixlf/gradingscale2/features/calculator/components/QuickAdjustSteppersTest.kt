package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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

    private fun assertOneLineLabels(width: Dp, fontScale: Float) = runComposeUiTest {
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

        val oneLine = labelBounds("-1.0").height
        listOf("-0.5", "+0.5", "+1.0").forEach { label ->
            assertEquals(oneLine, labelBounds(label).height, "height of $label")
            assertTrue(labelBounds(label).right <= width, "$label is inside the card")
        }
    }

    private fun SemanticsNodeInteractionsProvider.labelBounds(label: String) =
        onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
}
