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
import kotlinx.browser.document
import org.w3c.dom.ShadowRoot
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Moves on key down, unlike the other platforms: Compose does not pass on the key up of a text field on the web. The
 * event must be consumed here, because Compose would otherwise move the focus a second time.
 */
@Composable
actual fun Modifier.onPreviewTab(): Modifier {
    val focusManager = LocalFocusManager.current
    val inputModeManager = LocalInputModeManager.current

    return onPreviewKeyEvent { keyEvent ->
        if (keyEvent.key != Key.Tab || keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

        inputModeManager.requestInputMode(InputMode.Keyboard)
        keepingBrowserFocusInCompose {
            focusManager.moveFocus(if (keyEvent.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        }
        true
    }
}

/**
 * A text field has the browser's focus through a hidden `<input>`, which Compose removes when the field loses the focus.
 * The focus would then fall to the page, where Compose hears no keys, so the canvas takes it.
 *
 * The shadow root is looked up first, because it is found through the browser's focus, which is lost with the `<input>`.
 * The canvas gets the focus at once and not in a timer: when the next target is a text field, its own `<input>` appears
 * after this call and has to take the focus from the canvas, not the other way round.
 */
private inline fun keepingBrowserFocusInCompose(moveFocus: () -> Unit) {
    val composeRoot = document.activeElement?.shadowRoot
    moveFocus()
    composeRoot?.let(::focusCanvasIfFocusWasLost)
}

@OptIn(ExperimentalWasmJsInterop::class)
private fun focusCanvasIfFocusWasLost(composeRoot: ShadowRoot): Unit = js(
    """{
        if (composeRoot.activeElement) return;
        const canvas = composeRoot.querySelector('canvas');
        if (canvas) canvas.focus({ preventScroll: true });
    }""",
)
