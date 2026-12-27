package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * For a row that leaves the screen with its own click, placed before its `clickable`: desktop and web give a clickable
 * the focus on press (Android and iOS do not), and that focus would vanish with the row, so typing would reach nothing.
 * While pressed, a row without the focus cannot take it. A row that a keyboard gave the focus stays focusable, because
 * `canFocus = false` would also clear it: its click then could not tell to return the focus to the field, and a press
 * dragged off the row would lose it with nothing added.
 */
@Composable
internal fun Modifier.leaveFocusOnPress(): Modifier {
    var isPressed by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    return pointerInput(Unit) {
        awaitPointerEventScope {
            // Initial pass: ahead of the clickable, which asks for the focus in the Main pass.
            while (true) isPressed = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
        }
    }.focusProperties { canFocus = isFocused || !isPressed }.onFocusChanged { isFocused = it.isFocused }
}
