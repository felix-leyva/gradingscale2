package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_name_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

private val FIELD_SHAPE = RoundedCornerShape(4.dp)

/**
 * UI-mechanics level name input (TextFieldState sync like CriterionNameField): an external [value] is pushed in only
 * when it differs, and every edit goes out through [onValueChange]. Read as "Name of level 1".
 */
@Composable
internal fun LevelNameField(
    value: String,
    onValueChange: (String) -> Unit,
    number: Int,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val textFieldState = rememberTextFieldState(initialText = value)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val description = stringResource(Res.string.rubric_levels_name_cd, number)

    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) textFieldState.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.distinctUntilChanged().drop(1).collect { latestOnValueChange(it) }
    }

    BasicTextField(
        state = textFieldState,
        modifier = modifier.semantics { contentDescription = description },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(colorScheme.primary),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(FIELD_SHAPE)
                    .background(MaterialTheme.rubricColors.raisedCard)
                    .border(
                        if (isFocused) BorderStroke(2.dp, colorScheme.primary) else BorderStroke(1.dp, colorScheme.outline),
                        FIELD_SHAPE,
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) { innerTextField() }
        },
    )
}

@Composable
private fun LevelNameFieldPreview(darkTheme: Boolean, value: String) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        LevelNameField(value = value, onValueChange = {}, number = 1, modifier = Modifier.padding(8.dp))
    }
}

@Preview(widthDp = 240)
@Composable
private fun LevelNameFieldLightPreview() = LevelNameFieldPreview(darkTheme = false, value = "Excellent")

@Preview(widthDp = 240)
@Composable
private fun LevelNameFieldDarkPreview() = LevelNameFieldPreview(darkTheme = true, value = "Not yet")
