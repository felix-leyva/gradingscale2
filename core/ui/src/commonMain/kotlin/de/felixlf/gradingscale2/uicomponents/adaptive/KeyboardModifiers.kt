package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Longer than the gap between two frames of the sliding keyboard. Before the layout has shrunk, the request would find the
 * field in view and do nothing.
 */
private const val KEYBOARD_SETTLED_MILLIS = 100L

/**
 * Compose keeps only the line with the cursor in view when the keyboard opens. This also brings the rest of the field,
 * once the keyboard stands still, for the window behind a sheet and for the sheet itself: Android moves the two at
 * different times. A field higher than the room keeps its cursor line. Does nothing while the room is
 * [KeyboardRoom.Full].
 */
@Composable
fun Modifier.keepAboveKeyboard(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val isRoomScarce = currentKeyboardRoom() != KeyboardRoom.Full
    val keyboard by rememberUpdatedState(WindowInsets.ime)
    val keyboardOfWindow by rememberUpdatedState(LocalKeyboardOfWindow.current)
    val density = LocalDensity.current
    LaunchedEffect(isFocused, isRoomScarce, density) {
        if (isFocused && isRoomScarce) {
            // Both, never the larger one: the change of the smaller one would be lost.
            snapshotFlow { listOf(keyboard.getBottom(density), keyboardOfWindow.getBottom(density)) }.collectLatest {
                delay(KEYBOARD_SETTLED_MILLIS)
                requester.bringIntoView()
            }
        }
    }
    return bringIntoViewRequester(requester).onFocusChanged { isFocused = it.hasFocus }
}

/**
 * For the area around the fields: an iPhone has no key to close the keyboard, and in a low window Next and × can be hidden.
 * Reads the focus manager where it is applied: the one of the window behind cannot clear a focus inside a sheet. Nothing
 * while [room] is [KeyboardRoom.Full].
 */
@Composable
fun Modifier.closeKeyboardOnTap(room: KeyboardRoom): Modifier {
    val focusManager = LocalFocusManager.current
    return if (room == KeyboardRoom.Full) {
        this
    } else {
        pointerInput(focusManager) { detectTapGestures { focusManager.clearFocus() } }
    }
}
