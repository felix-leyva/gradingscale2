package de.felixlf.gradingscale2.utils

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * The TextFieldState of a field that mirrors a UIState [value]: edits go out through [onValueChange], external changes
 * come in, and a late echo of the user's own typing is ignored, so fast typing never loses letters
 * ([TextFieldEchoTracker]). The first [value] is never reported as an edit.
 *
 * @param normalize Maps texts the UIState cannot tell apart to one form; the field keeps its own text for them.
 */
@Composable
fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
    normalize: (String) -> String = { it },
): TextFieldState {
    val textFieldState = rememberTextFieldState(initialText = value)
    val echoTracker = remember(textFieldState) { TextFieldEchoTracker(value, normalize) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(echoTracker, value) {
        val isExternalChange = echoTracker.receive(value)
        if (isExternalChange && normalize(textFieldState.text.toString()) != normalize(value)) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(echoTracker) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (echoTracker.recordEdit(text)) latestOnValueChange(text)
        }
    }
    return textFieldState
}
