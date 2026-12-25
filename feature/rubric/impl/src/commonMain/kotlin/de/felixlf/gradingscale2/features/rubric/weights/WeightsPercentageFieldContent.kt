package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_field_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_percent_suffix
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightFieldFeedback
import de.felixlf.gradingscale2.features.rubric.components.SingleParagraphInputTransformation
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import de.felixlf.gradingscale2.utils.onPreviewTab
import org.jetbrains.compose.resources.stringResource

private val FIELD_BASE_WIDTH = 56.dp
private val FIELD_MIN_HEIGHT = 40.dp

/**
 * Stateless decoration and [BasicTextField] rendering paired with an external `%` unit label. [errorText] is the
 * reason a value is invalid; non-null makes the field red and is what a screen reader announces as the error.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightsPercentageFieldContent(
    textFieldState: TextFieldState,
    criterionName: String,
    enabled: Boolean,
    errorText: String?,
    interactionSource: MutableInteractionSource,
    onCommit: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val fieldDescription = stringResource(Res.string.rubric_weights_field_cd, criterionName)
    val isError = errorText != null
    val suffixText = stringResource(Res.string.rubric_weights_percent_suffix)

    val textColor = when {
        !enabled -> colorScheme.onSurface.copy(alpha = 0.38f)
        isError -> colorScheme.error
        else -> colorScheme.onSurface
    }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = textColor,
        textAlign = TextAlign.End,
    )
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = rubricColors.raisedCard,
        unfocusedContainerColor = rubricColors.raisedCard,
        disabledContainerColor = rubricColors.raisedCard,
        errorContainerColor = rubricColors.raisedCard,
        focusedBorderColor = colorScheme.primary,
        unfocusedBorderColor = colorScheme.outline,
        disabledBorderColor = colorScheme.outlineVariant,
        errorBorderColor = colorScheme.error,
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicTextField(
            state = textFieldState,
            enabled = enabled,
            modifier = Modifier
                .width(FIELD_BASE_WIDTH * fontScale)
                .defaultMinSize(minHeight = FIELD_MIN_HEIGHT)
                .keepAboveKeyboard()
                .onPreviewTab()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown &&
                        (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                    ) {
                        onCommit()
                        true
                    } else {
                        false
                    }
                }
                .semantics {
                    contentDescription = fieldDescription
                    errorText?.let(::error)
                },
            textStyle = textStyle,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = KeyboardActionHandler { onCommit() },
            lineLimits = TextFieldLineLimits.SingleLine,
            inputTransformation = SingleParagraphInputTransformation,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(if (isError) colorScheme.error else colorScheme.primary),
            decorator = { innerTextField ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = textFieldState.text.toString(),
                    innerTextField = innerTextField,
                    enabled = enabled,
                    singleLine = true,
                    visualTransformation = VisualTransformation.None,
                    interactionSource = interactionSource,
                    isError = isError,
                    colors = fieldColors,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    container = {
                        OutlinedTextFieldDefaults.Container(
                            enabled = enabled,
                            isError = isError,
                            interactionSource = interactionSource,
                            colors = fieldColors,
                            shape = RoundedCornerShape(4.dp),
                            focusedBorderThickness = 2.dp,
                            unfocusedBorderThickness = if (isError) 2.dp else 1.dp,
                        )
                    },
                )
            },
        )
        Text(
            text = suffixText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) colorScheme.onSurfaceVariant else colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun WeightsPercentageFieldContentPreviewRow(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightsPercentageFieldContent(
                textFieldState = rememberTextFieldState(initialText = "50"),
                criterionName = "Grammar",
                enabled = true,
                errorText = null,
                interactionSource = remember { MutableInteractionSource() },
            )
            WeightsPercentageFieldContent(
                textFieldState = rememberTextFieldState(initialText = "80"),
                criterionName = "Grammar",
                enabled = true,
                errorText = weightFieldErrorText(WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25)),
                interactionSource = remember { MutableInteractionSource() },
            )
            WeightsPercentageFieldContent(
                textFieldState = rememberTextFieldState(initialText = "25"),
                criterionName = "Accents",
                enabled = false,
                errorText = null,
                interactionSource = remember { MutableInteractionSource() },
            )
        }
    }
}

@Preview
@Composable
private fun WeightsPercentageFieldContentLightPreview() {
    WeightsPercentageFieldContentPreviewRow(darkTheme = false)
}

@Preview
@Composable
private fun WeightsPercentageFieldContentDarkPreview() {
    WeightsPercentageFieldContentPreviewRow(darkTheme = true)
}
