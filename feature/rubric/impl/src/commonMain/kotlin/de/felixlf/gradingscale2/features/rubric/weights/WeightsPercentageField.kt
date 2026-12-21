package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightFieldFeedback
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

/**
 * Whole-number percentage input synchronizing Compose `TextFieldState` with external draft state
 * and focus transitions while leaving validation and 1.5 s debounce/revert ownership inside
 * `WeightsEditorUIModelImpl` (delegating rendering to [WeightsPercentageFieldContent]). [errorText] replaces the former
 * isError flag: the screen reader's error must be the reason ("Max. 75% · 25% is locked"), not the field label, and a
 * non-null reason is what makes the field red.
 */
@Composable
internal fun WeightsPercentageField(
    fieldText: String,
    criterionName: String,
    enabled: Boolean,
    errorText: String?,
    onTextChange: (String) -> Unit = {},
    onCommit: () -> Unit = {},
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val textFieldState = rememberTextFieldState(initialText = fieldText)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val latestFieldText by rememberUpdatedState(fieldText)
    val latestOnTextChange by rememberUpdatedState(onTextChange)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val latestOnFocused by rememberUpdatedState(onFocused)

    LaunchedEffect(fieldText) {
        if (textFieldState.text.toString() != fieldText) {
            textFieldState.setTextAndPlaceCursorAtEnd(fieldText)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .collect { updated ->
                if (updated != latestFieldText) {
                    latestOnTextChange(updated)
                }
            }
    }

    LaunchedEffect(interactionSource) {
        snapshotFlow { isFocused }
            .distinctUntilChanged()
            .drop(1)
            .collect { focused ->
                if (focused) {
                    latestOnFocused()
                    textFieldState.edit { selectAll() }
                } else {
                    latestOnCommit()
                }
            }
    }

    WeightsPercentageFieldContent(
        textFieldState = textFieldState,
        criterionName = criterionName,
        enabled = enabled,
        errorText = errorText,
        interactionSource = interactionSource,
        onCommit = { latestOnCommit() },
        modifier = modifier,
    )
}

@Preview
@Composable
private fun WeightsPercentageFieldLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightsPercentageField(fieldText = "50", criterionName = "Grammar", enabled = true, errorText = null)
            WeightsPercentageField(
                fieldText = "80",
                criterionName = "Grammar",
                enabled = true,
                errorText = weightFieldErrorText(WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25)),
            )
            WeightsPercentageField(fieldText = "25", criterionName = "Accents", enabled = false, errorText = null)
        }
    }
}

@Preview
@Composable
private fun WeightsPercentageFieldDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightsPercentageField(fieldText = "50", criterionName = "Grammar", enabled = true, errorText = null)
            WeightsPercentageField(
                fieldText = "80",
                criterionName = "Grammar",
                enabled = true,
                errorText = weightFieldErrorText(WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25)),
            )
            WeightsPercentageField(fieldText = "25", criterionName = "Accents", enabled = false, errorText = null)
        }
    }
}
