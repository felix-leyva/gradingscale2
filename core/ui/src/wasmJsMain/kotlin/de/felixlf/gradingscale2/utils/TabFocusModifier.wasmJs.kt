package de.felixlf.gradingscale2.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager

/**
 * Moves on key down, unlike the other platforms: Compose does not pass on the key up of a text field on the web. The
 * event must be consumed here, because Compose would otherwise move the focus a second time. The browser's focus, which
 * a text field takes from the canvas, is brought back by `:composeApp` for every way of leaving a field.
 */
@Composable
actual fun Modifier.onPreviewTab(): Modifier {
    val focusManager = LocalFocusManager.current
    val inputModeManager = LocalInputModeManager.current

    return onPreviewKeyEvent { keyEvent ->
        if (keyEvent.key != Key.Tab || keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

        inputModeManager.requestInputMode(InputMode.Keyboard)
        focusManager.moveFocus(if (keyEvent.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        true
    }
}
