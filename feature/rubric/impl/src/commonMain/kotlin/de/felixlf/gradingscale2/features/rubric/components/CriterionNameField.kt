package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.onPreviewTab
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/**
 * UI-mechanics criterion name input owning [TextFieldState] synchronization and focus traversal,
 * delegating visual rendering to [CriterionNameFieldContent].
 */
@Composable
internal fun CriterionNameField(
    value: String,
    onValueChange: (String) -> Unit,
    contentDescription: String,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .collect { updated ->
                latestOnValueChange(updated)
            }
    }

    CriterionNameFieldContent(
        textFieldState = textFieldState,
        isFocused = isFocused,
        contentDescription = contentDescription,
        fontWeight = fontWeight,
        interactionSource = interactionSource,
        onMoveFocusNext = { focusManager.moveFocus(FocusDirection.Next) },
        modifier = modifier,
    )
}

/**
 * Stateless criterion name field rendering word-wrapped single-paragraph text, error outline,
 * and the non-blocking "Name missing" placeholder.
 */
@Composable
internal fun CriterionNameFieldContent(
    textFieldState: TextFieldState,
    isFocused: Boolean,
    contentDescription: String,
    fontWeight: FontWeight,
    interactionSource: MutableInteractionSource,
    onMoveFocusNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val currentText = textFieldState.text.toString()
    val isBlank = currentText.isBlank()
    val nameMissingLabel = stringResource(Res.string.rubric_criteria_name_missing)

    val borderStroke = when {
        isBlank -> BorderStroke(2.dp, colorScheme.error)
        isFocused -> BorderStroke(2.dp, colorScheme.primary)
        else -> BorderStroke(1.dp, colorScheme.outline)
    }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = fontWeight,
        color = colorScheme.onSurface,
    )

    BasicTextField(
        state = textFieldState,
        modifier = modifier
            .fillMaxWidth()
            .onPreviewTab()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                ) {
                    onMoveFocusNext()
                    true
                } else {
                    false
                }
            }
            .semantics {
                this.contentDescription = contentDescription
                if (isBlank) {
                    error(nameMissingLabel)
                }
            },
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        onKeyboardAction = KeyboardActionHandler { onMoveFocusNext() },
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1),
        inputTransformation = SingleParagraphInputTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (isBlank) colorScheme.error else colorScheme.primary),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(rubricColors.raisedCard)
                    .border(border = borderStroke, shape = RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (currentText.isEmpty() || (isBlank && !isFocused)) {
                    Text(
                        text = nameMissingLabel,
                        style = textStyle,
                        color = colorScheme.error,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                innerTextField()
            }
        },
    )
}

@Preview
@Composable
private fun CriterionNameFieldFilledLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriterionNameFieldContent(
            textFieldState = rememberTextFieldState(initialText = "Vocabulary"),
            isFocused = false,
            contentDescription = "Name of main criterion",
            fontWeight = FontWeight.Medium,
            interactionSource = remember { MutableInteractionSource() },
            onMoveFocusNext = {},
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun CriterionNameFieldMissingDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriterionNameFieldContent(
            textFieldState = rememberTextFieldState(initialText = ""),
            isFocused = false,
            contentDescription = "Name of sub-criterion",
            fontWeight = FontWeight.Normal,
            interactionSource = remember { MutableInteractionSource() },
            onMoveFocusNext = {},
            modifier = Modifier.padding(8.dp),
        )
    }
}
