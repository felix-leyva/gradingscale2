package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** With a large font the fields take a row each instead of breaking their labels (#252). */
@OptIn(ExperimentalTestApi::class)
class CalculatorParametersCardTest {
    private val labels = listOf("Total points", "Points", "Percentage", "Grade Name")

    @Test
    fun labels_stayOnOneLine_withALargeFontOnAPhone() = runComposeUiTest {
        show(width = 380.dp, fontScale = 2f)

        val oneLine = bounds("Points").height
        labels.forEach { assertEquals(oneLine, bounds(it).height, "height of $it") }
        assertTrue(bounds("Points").top > bounds("Total points").bottom, "one field per row")
    }

    @Test
    fun fieldsShareARow_inTheDefaultDesktopWindow() = assertTwoInARow(width = 330.dp, fontScale = 1f)

    @Test
    fun fieldsShareARow_onASmallPhone() = assertTwoInARow(width = 288.dp, fontScale = 1f)

    @Test
    fun fieldsStayInPlace_withLongValues() = runComposeUiTest {
        show(width = 288.dp, fontScale = 1f, total = "123456789.5", grade = "Befriedigend")

        assertEquals(bounds("Total points").top, bounds("Points").top)
        assertEquals(bounds("Percentage").top, bounds("Grade Name").top)
    }

    private fun assertTwoInARow(width: Dp, fontScale: Float) = runComposeUiTest {
        show(width, fontScale)

        assertEquals(bounds("Total points").top, bounds("Points").top)
        assertEquals(bounds("Percentage").top, bounds("Grade Name").top)
        val oneLine = bounds("Points").height
        labels.forEach { assertEquals(oneLine, bounds(it).height, "height of $it") }
    }

    private fun ComposeUiTest.show(width: Dp, fontScale: Float, total: String = "100", grade: String = "B") = setContent {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
            AppTheme {
                CalculatorParametersCard(
                    totalPointsState = rememberTextFieldState(total),
                    pointState = rememberTextFieldState("85"),
                    percentageState = rememberTextFieldState("85"),
                    availableGradeNames = persistentListOf("A", grade),
                    selectedGradeName = grade,
                    onSelectGradeName = {},
                    totalPointsFocusRequester = remember { FocusRequester() },
                    pointsFocusRequester = remember { FocusRequester() },
                    percentageFocusRequester = remember { FocusRequester() },
                    modifier = Modifier.width(width),
                )
            }
        }
    }

    private fun ComposeUiTest.bounds(label: String) =
        onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
}
