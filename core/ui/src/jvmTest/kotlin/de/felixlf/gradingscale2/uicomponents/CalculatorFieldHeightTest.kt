package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Smaller text makes a field lower than the standard one, unless it asks for the standard height (#385). */
@OptIn(ExperimentalTestApi::class)
class CalculatorFieldHeightTest {
    @Test
    fun withStandardHeight_smallTextIsAsHighAsTheStandardField() = assertStandardHeight(fontScale = 1f)

    /** Here the text is higher than Material's minimum, so a difference shows with any font. */
    @Test
    fun withStandardHeight_smallTextIsAsHighAsTheStandardField_withALargeFont() = assertStandardHeight(fontScale = 2f)

    @Test
    fun byDefault_aFieldHasTheHeightOfItsOwnText() = assertOwnHeight(fontScale = 1f)

    @Test
    fun byDefault_aFieldHasTheHeightOfItsOwnText_withALargeFont() = assertOwnHeight(fontScale = 2f)

    @Test
    fun byDefault_smallTextIsLowerThanTheStandardField_withALargeFont() = runComposeUiTest {
        show(fontScale = 2f) {
            StandardField()
            Dropdown(MaterialTheme.typography.titleMedium, keepStandardHeight = false)
        }

        assertTrue(height(DROPDOWN) < height(STANDARD), "${height(DROPDOWN)} < ${height(STANDARD)}")
    }

    private fun assertStandardHeight(fontScale: Float) = smallStyles.forEach { (name, style) ->
        runComposeUiTest {
            show(fontScale) {
                StandardField()
                Field(style(), keepStandardHeight = true)
                Dropdown(style(), keepStandardHeight = true)
            }

            assertEquals(height(STANDARD), height(FIELD), "text field with $name")
            assertEquals(height(STANDARD), height(DROPDOWN), "dropdown with $name")
        }
    }

    private fun assertOwnHeight(fontScale: Float) = smallStyles.forEach { (name, style) ->
        runComposeUiTest {
            show(fontScale) {
                PlainMaterialField(style())
                Field(style(), keepStandardHeight = false)
                Dropdown(style(), keepStandardHeight = false)
            }

            assertEquals(height(PLAIN), height(FIELD), "text field with $name")
            assertEquals(height(PLAIN), height(DROPDOWN), "dropdown with $name")
        }
    }

    private fun ComposeUiTest.show(fontScale: Float, fields: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
            AppTheme { Column { fields() } }
        }
    }

    @Composable
    private fun StandardField() = CalculatorTextField(
        modifier = Modifier.testTag(STANDARD).width(FIELD_WIDTH),
        state = rememberTextFieldState("85"),
        label = LABEL,
    )

    @Composable
    private fun Field(textStyle: TextStyle, keepStandardHeight: Boolean) = CalculatorTextField(
        modifier = Modifier.testTag(FIELD).width(FIELD_WIDTH),
        state = rememberTextFieldState("85"),
        label = LABEL,
        textStyle = textStyle,
        keepStandardHeight = keepStandardHeight,
    )

    @Composable
    private fun Dropdown(textStyle: TextStyle, keepStandardHeight: Boolean) = DropboxSelector(
        elements = persistentListOf("A", "B"),
        selectedElement = "B",
        onSelectElement = {},
        modifier = Modifier.testTag(DROPDOWN).width(FIELD_WIDTH),
        label = LABEL,
        textStyle = textStyle,
        keepStandardHeight = keepStandardHeight,
    )

    /** Material's decoration around the bare text: the reference for a field that keeps the height of its own text. */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PlainMaterialField(textStyle: TextStyle) {
        val state = rememberTextFieldState("85")
        val interactionSource = remember { MutableInteractionSource() }
        BasicTextField(
            modifier = Modifier.testTag(PLAIN).width(FIELD_WIDTH),
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = textStyle,
            interactionSource = interactionSource,
            decorator = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = state.text.toString(),
                    innerTextField = innerTextField,
                    enabled = true,
                    singleLine = true,
                    label = { Text(LABEL) },
                    interactionSource = interactionSource,
                    visualTransformation = VisualTransformation.None,
                )
            },
        )
    }

    private fun ComposeUiTest.height(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot().height

    private companion object {
        /** The styles which the app uses in these fields, besides the standard one. */
        val smallStyles: Map<String, @Composable () -> TextStyle> = mapOf(
            "bodyMedium" to { MaterialTheme.typography.bodyMedium },
            "titleSmall" to { MaterialTheme.typography.titleSmall },
            "titleMedium" to { MaterialTheme.typography.titleMedium },
        )

        /** Wide enough for the label on one line: a wrapped label makes the field higher. */
        val FIELD_WIDTH = 300.dp
        const val LABEL = "Percentage"
        const val STANDARD = "standard field"
        const val PLAIN = "plain Material field"
        const val FIELD = "field"
        const val DROPDOWN = "dropdown"
    }
}
