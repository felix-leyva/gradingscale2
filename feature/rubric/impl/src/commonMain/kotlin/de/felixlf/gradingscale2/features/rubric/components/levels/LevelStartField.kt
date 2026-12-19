package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_start_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

private val FIELD_SHAPE = RoundedCornerShape(4.dp)
private const val MAX_DIGITS = 3

/** Digits only, at most 3 ("120" stays visible next to its "Must be 100% or less" error, OQ-6). */
private val DigitsOnly = InputTransformation {
    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
}.then(InputTransformation.maxLength(MAX_DIGITS))

/**
 * UI-mechanics "starts at" input, right-aligned, emitting Int? (blank → null). An external [value] is pushed in only
 * when it differs from (parsed text ?: 0), so clearing the field does not snap back to "0" while the teacher types.
 * Red border when [errorText] is set; read as "Level 1 starts at percent", and the error announces [errorText] itself.
 */
@Composable
internal fun LevelStartField(
    value: Int,
    errorText: String?,
    number: Int,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val textFieldState = rememberTextFieldState(initialText = value.toString())
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val description = stringResource(Res.string.rubric_levels_start_cd, number)
    val isError = errorText != null

    LaunchedEffect(value) {
        if ((textFieldState.text.toString().toIntOrNull() ?: 0) != value) textFieldState.setTextAndPlaceCursorAtEnd(value.toString())
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString().toIntOrNull() }.distinctUntilChanged().drop(1).collect { latestOnValueChange(it) }
    }

    val border = when {
        isError -> BorderStroke(if (isFocused) 2.dp else 1.dp, colorScheme.error)
        isFocused -> BorderStroke(2.dp, colorScheme.primary)
        else -> BorderStroke(1.dp, colorScheme.outline)
    }
    BasicTextField(
        state = textFieldState,
        modifier = modifier.semantics {
            contentDescription = description
            if (errorText != null) error(errorText)
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colorScheme.onSurface, textAlign = TextAlign.End),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        inputTransformation = DigitsOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (isError) colorScheme.error else colorScheme.primary),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(FIELD_SHAPE)
                    .background(MaterialTheme.rubricColors.raisedCard)
                    .border(border, FIELD_SHAPE)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { innerTextField() }
        },
    )
}

/** Design 3.4rem; grows with the font scale instead of clipping "120". The fixed "0" of the last row uses it too. */
internal fun Modifier.levelStartWidth(): Modifier = widthIn(min = 54.dp).width(IntrinsicSize.Max)

@Composable
private fun LevelStartFieldPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LevelStartField(value = 80, errorText = null, number = 1, onValueChange = {}, modifier = Modifier.levelStartWidth())
            LevelStartField(
                value = 120,
                errorText = "Must be 100% or less",
                number = 2,
                onValueChange = {},
                modifier = Modifier.levelStartWidth(),
            )
        }
    }
}

@Preview
@Composable
private fun LevelStartFieldLightPreview() = LevelStartFieldPreview(darkTheme = false)

@Preview
@Composable
private fun LevelStartFieldDarkPreview() = LevelStartFieldPreview(darkTheme = true)
