package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** A dropdown stands beside text fields, so its smaller text must not make it lower than they are (#385). */
@OptIn(ExperimentalTestApi::class)
class CalculatorFieldHeightTest {
    @Test
    fun dropdowns_areAsHighAsATextField() = assertEqualHeights(fontScale = 1f)

    /** Here the text is higher than Material's minimum, so a difference shows with any font. */
    @Test
    fun dropdowns_areAsHighAsATextField_withALargeFont() = assertEqualHeights(fontScale = 2f)

    private fun assertEqualHeights(fontScale: Float) = runComposeUiTest {
        show(fontScale)

        val textField = height(TEXT_FIELD)
        assertEquals(textField, height(DEFAULT_DROPDOWN), "dropdown with the default style")
        assertEquals(textField, height(MEDIUM_DROPDOWN), "dropdown with titleMedium")
    }

    private fun ComposeUiTest.show(fontScale: Float) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
            AppTheme {
                Column {
                    CalculatorTextField(
                        modifier = Modifier.testTag(TEXT_FIELD).width(FIELD_WIDTH),
                        state = rememberTextFieldState("85"),
                        label = "Percentage",
                    )
                    DropboxSelector(
                        elements = persistentListOf("A", "B"),
                        selectedElement = "B",
                        onSelectElement = {},
                        modifier = Modifier.testTag(DEFAULT_DROPDOWN).width(FIELD_WIDTH),
                        label = "Grade Name",
                    )
                    DropboxSelector(
                        elements = persistentListOf("A", "B"),
                        selectedElement = "B",
                        onSelectElement = {},
                        modifier = Modifier.testTag(MEDIUM_DROPDOWN).width(FIELD_WIDTH),
                        label = "Grade Name",
                        textStyle = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.height(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot().height

    private companion object {
        /** Wide enough for the labels on one line: a wrapped label makes the field higher. */
        val FIELD_WIDTH = 300.dp
        const val TEXT_FIELD = "text field"
        const val DEFAULT_DROPDOWN = "default dropdown"
        const val MEDIUM_DROPDOWN = "medium dropdown"
    }
}
