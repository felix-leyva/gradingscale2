package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_invalid
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_placeholder
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

private val FIELD_SHAPE = RoundedCornerShape(4.dp)

/** Design 5.5rem; scaled with the font (spec §11 "number widths scale with text"). */
private val FIELD_WIDTH = 88.dp

/**
 * The exact percentage input. Owns its TextFieldState (LevelNameField / CriterionNameField sync): an external [value]
 * is pushed in only when it differs, and edits go out through snapshotFlow + drop(1), so typing never round-trips
 * through the asynchronous uiState (no lost keystrokes, no cursor jumps). The caller keys it on the criterion, so
 * auto-advance and a prefill start a fresh field. Focus scrolls it into view above the keyboard; Done applies.
 */
@Composable
internal fun ExactPercentField(
    value: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val textFieldState = rememberTextFieldState(initialText = value)
    val interactionSource = remember { MutableInteractionSource() }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val description = stringResource(Res.string.rubric_grading_exact_cd)
    val errorText = stringResource(Res.string.rubric_grading_exact_invalid)

    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) textFieldState.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.distinctUntilChanged().drop(1).collect { latestOnValueChange(it) }
    }
    LaunchedEffect(isFocused) {
        if (isFocused) bringIntoViewRequester.bringIntoView()
    }

    val border = when {
        isError -> BorderStroke(if (isFocused) 2.dp else 1.dp, colorScheme.error)
        isFocused -> BorderStroke(2.dp, colorScheme.primary)
        else -> BorderStroke(1.dp, colorScheme.outline)
    }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = colorScheme.onSurface, fontSize = 16.sp, textAlign = TextAlign.End)
    BasicTextField(
        state = textFieldState,
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .semantics {
                contentDescription = description
                if (isError) error(errorText)
            },
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        onKeyboardAction = { onDone() },
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (isError) colorScheme.error else colorScheme.primary),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .widthIn(min = fontScaledSize(FIELD_WIDTH))
                    .heightIn(min = 48.dp)
                    .clip(FIELD_SHAPE)
                    .background(MaterialTheme.rubricColors.raisedCard)
                    .border(border, FIELD_SHAPE)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (textFieldState.text.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.rubric_grading_exact_placeholder),
                        style = textStyle.copy(color = colorScheme.onSurfaceVariant),
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun ExactPercentFieldPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExactPercentField(value = "", isError = false, onValueChange = {}, onDone = {})
            ExactPercentField(value = "72,5", isError = false, onValueChange = {}, onDone = {})
            ExactPercentField(value = "101", isError = true, onValueChange = {}, onDone = {})
        }
    }
}

@Preview
@Composable
private fun ExactPercentFieldLightPreview() = ExactPercentFieldPreview(darkTheme = false)

@Preview
@Composable
private fun ExactPercentFieldDarkPreview() = ExactPercentFieldPreview(darkTheme = true)

@Preview(fontScale = 2f)
@Composable
private fun ExactPercentFieldHugeFontPreview() = ExactPercentFieldPreview(darkTheme = false)
