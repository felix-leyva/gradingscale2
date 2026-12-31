package de.felixlf.gradingscale2.uicomponents.screenreader

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * For the title of a modal, of one step in it, or of a [ScreenReaderStep]: a heading that TalkBack reads first when it
 * appears. Otherwise TalkBack goes to the first thing it finds, the drag handle or "Close sheet", and says nothing about
 * the new content. It follows the input focus, so the title takes that; without a screen reader the title cannot be
 * focused at all.
 *
 * Do not give the sheet a changing pane title for this: TalkBack then waits for a new window, ignores the focus asked for
 * here and goes to the drag handle.
 */
@Composable
fun Modifier.screenReaderTitle(): Modifier {
    val heading = semantics { heading() }
    val turn = LocalScreenReaderTurn.current ?: return heading
    val focusRequester = remember { FocusRequester() }
    var isItsTurn by remember { mutableStateOf(false) }
    LaunchedEffect(turn) {
        if (turn.await()) {
            isItsTurn = true
            focusRequester.requestFocus()
        }
    }
    return heading
        .focusRequester(focusRequester)
        // Not before its turn: a focus that the opening window hands out is not reported to TalkBack.
        .focusProperties { canFocus = isItsTurn }
        .focusable()
}
