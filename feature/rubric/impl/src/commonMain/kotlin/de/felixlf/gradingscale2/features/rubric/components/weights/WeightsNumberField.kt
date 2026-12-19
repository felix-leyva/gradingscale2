package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_field_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val FIELD_WIDTH = 54.dp
private val FIELD_MIN_HEIGHT = 40.dp
private val FIELD_CORNER_RADIUS = 4.dp
private val FIELD_NORMAL_BORDER = 1.dp
private val FIELD_ERROR_BORDER = 2.dp
private const val DISABLED_TEXT_ALPHA = 0.38f

/**
 * Whole-number percentage input styled with a `4 dp` radius on `rubricColors.raisedCard`,
 * `1 dp outline` normally, and `2 dp error` when [fieldError] is active.
 */
@Composable
internal fun WeightsNumberField(
    index: Int,
    displayName: String,
    text: String,
    enabled: Boolean,
    fieldError: WeightsEditorFieldError?,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    val rubricColors = MaterialTheme.rubricColors
    val fieldShape = RoundedCornerShape(FIELD_CORNER_RADIUS)
    val borderWidth = if (fieldError != null) FIELD_ERROR_BORDER else FIELD_NORMAL_BORDER
    val borderColor = if (fieldError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
    val textColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_TEXT_ALPHA)
    }
    val accessibilityLabel = stringResource(Res.string.rubric_weights_field_cd, displayName)
    val errorDescription = fieldError?.let { error -> weightsEditorFieldErrorText(error) }
    var wasFocused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { updated -> onCommand(WeightsEditorCommand.ChangeFieldText(index = index, text = updated)) },
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = textColor,
                textAlign = TextAlign.End,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { onCommand(WeightsEditorCommand.SubmitField(index)) },
            ),
            modifier = Modifier
                .width(FIELD_WIDTH)
                .heightIn(min = FIELD_MIN_HEIGHT)
                .background(color = rubricColors.raisedCard, shape = fieldShape)
                .border(width = borderWidth, color = borderColor, shape = fieldShape)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        wasFocused = true
                        onCommand(WeightsEditorCommand.FocusCriterion(index))
                    } else if (wasFocused) {
                        wasFocused = false
                        onCommand(WeightsEditorCommand.BlurField(index))
                    }
                }
                .semantics {
                    contentDescription = accessibilityLabel
                    if (errorDescription != null) error(errorDescription)
                }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterEnd) {
                    innerTextField()
                }
            },
        )
        Text(
            text = "%",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Preview(name = "Number Field Normal Light")
@Composable
private fun WeightsNumberFieldLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsNumberField(index = 0, displayName = "Grammar", text = "50", enabled = true, fieldError = null)
    }
}

@Preview(name = "Number Field Error Dark")
@Composable
private fun WeightsNumberFieldErrorDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsNumberField(
            index = 0,
            displayName = "Grammar",
            text = "80",
            enabled = true,
            fieldError = WeightsEditorFieldError.MaxExceeded(maxPercent = 75, lockedPercent = 25),
        )
    }
}
