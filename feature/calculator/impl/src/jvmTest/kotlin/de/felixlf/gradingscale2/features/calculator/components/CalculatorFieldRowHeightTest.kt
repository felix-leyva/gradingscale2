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

/** The grade dropdown has smaller text than the fields around it and must still be as high as they are (#385). */
@OptIn(ExperimentalTestApi::class)
class CalculatorFieldRowHeightTest {
    @Test
    fun allFieldsAreEquallyHigh() = assertEqualFields(width = 330.dp, fontScale = 1f)

    /** Here the text is higher than Material's minimum, so a difference shows with any font. */
    @Test
    fun allFieldsAreEquallyHigh_withALargeFont() = assertEqualFields(width = 700.dp, fontScale = 2f)

    private fun assertEqualFields(width: Dp, fontScale: Float) = runComposeUiTest {
        show(width, fontScale)

        val percentage = field("Percentage")
        assertEquals(percentage.top, field("Grade Name").top, "both in one row")
        listOf("Total points", "Points", "Grade Name").forEach {
            assertEquals(percentage.height, field(it).height, "height of $it")
        }
    }

    private fun ComposeUiTest.show(width: Dp, fontScale: Float) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
            AppTheme {
                CalculatorParametersCard(
                    totalPointsState = rememberTextFieldState("100"),
                    pointState = rememberTextFieldState("85"),
                    percentageState = rememberTextFieldState("85"),
                    availableGradeNames = persistentListOf("A", "B"),
                    selectedGradeName = "B",
                    onSelectGradeName = {},
                    totalPointsFocusRequester = remember { FocusRequester() },
                    pointsFocusRequester = remember { FocusRequester() },
                    percentageFocusRequester = remember { FocusRequester() },
                    modifier = Modifier.width(width),
                )
            }
        }
    }

    /** The whole field: in the merged tree it has the text of its label. */
    private fun ComposeUiTest.field(label: String) = onNodeWithText(label).getUnclippedBoundsInRoot()
}
