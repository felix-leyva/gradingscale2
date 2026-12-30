package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import de.felixlf.gradingscale2.utils.NumericInputFilter
import de.felixlf.gradingscale2.utils.onPreviewTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorTextField(
    modifier: Modifier = Modifier,
    state: TextFieldState,
    label: String? = null,
    selectAllOnFocus: Boolean = true,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default.copy(
        keyboardType = KeyboardType.Decimal,
        imeAction = ImeAction.Done,
    ),
    textStyle: TextStyle = standardTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    inputTransformation: InputTransformation? = null,
    /** 1 where the room above the field fits one line: a wrapped floating label reaches twice as high. */
    labelMaxLines: Int = Int.MAX_VALUE,
    /** For a field with a smaller [textStyle] beside fields with the default one: makes it as high as they are. */
    keepStandardHeight: Boolean = false,
) {
    val isFocused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(isFocused, selectAllOnFocus) {
        syncSelectionWithFocus(state, isFocused, selectAllOnFocus)
    }

    val applyNumericFilter = shouldApplyNumericFilter(readOnly, keyboardOptions.keyboardType)
    val decimalSeparator = LocalDecimalSeparator.current
    val combinedTransformation = remember(inputTransformation, applyNumericFilter, decimalSeparator) {
        if (applyNumericFilter) {
            val numericFilter = NumericInputFilter(decimalSeparator = decimalSeparator)
            if (inputTransformation != null) {
                // Chain both transformations
                InputTransformation {
                    numericFilter.run { transformInput() }
                    inputTransformation.run { transformInput() }
                }
            } else {
                numericFilter
            }
        } else {
            inputTransformation
        }
    }

    val modifierWithTabHandler = modifier.onPreviewTab()

    BasicTextField(
        modifier = modifierWithTabHandler,
        state = state,
        enabled = enabled,
        readOnly = readOnly,
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
        keyboardOptions = keyboardOptions,
        textStyle = textStyle,
        interactionSource = interactionSource,
        inputTransformation = combinedTransformation,
        decorator = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = state.text.toString(),
                innerTextField = if (keepStandardHeight) ({ StandardLineHeight(innerTextField) }) else innerTextField,
                enabled = enabled,
                singleLine = singleLine,
                label = { label?.let { Text(it, maxLines = labelMaxLines, overflow = TextOverflow.Ellipsis) } },
                interactionSource = interactionSource,
                visualTransformation = visualTransformation,
            )
        },
    )
}

private val standardTextStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge

/** Keeps room for a line of the standard style, whatever the font and the font scale (#385). */
@Composable
private fun StandardLineHeight(innerTextField: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.CenterStart, propagateMinConstraints = true) {
        Text(text = "", style = standardTextStyle, modifier = Modifier.clearAndSetSemantics {})
        innerTextField()
    }
}

internal fun shouldApplyNumericFilter(
    readOnly: Boolean,
    keyboardType: KeyboardType,
): Boolean = !readOnly && (keyboardType == KeyboardType.Decimal || keyboardType == KeyboardType.Number)

internal fun syncSelectionWithFocus(
    state: TextFieldState,
    isFocused: Boolean,
    selectAllOnFocus: Boolean,
) {
    if (isFocused && selectAllOnFocus) {
        state.edit { selectAll() }
    } else if (!isFocused && !state.selection.collapsed) {
        state.edit { selection = TextRange(length) }
    }
}
