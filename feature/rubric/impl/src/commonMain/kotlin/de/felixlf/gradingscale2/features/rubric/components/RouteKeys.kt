package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * Always-on back handler of a full-screen route. Compose it inside the NavDisplay entry, i.e. after NavDisplay's own:
 * the most recently added enabled handler wins, so back never pops the route before [onBack] decided what it means.
 */
@Composable
internal fun RouteBackHandler(onBack: () -> Unit) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCancelled = {},
        onBackCompleted = onBack,
    )
}

/**
 * Desktop Esc on the root of a route: consumed on KeyDown only, so the desktop's own Esc → back mapping (also KeyDown)
 * never fires a second Back. Dialogs, sheets and the exposed dropdown are separate windows / popups and handle Esc
 * first. [onFocusWithinChange] lets the screen request root focus only when nothing inside has focus
 * ([RouteRootFocus]), so Esc works without a click and never steals focus from a field.
 */
internal fun Modifier.routeEscapeKey(
    focusRequester: FocusRequester,
    onFocusWithinChange: (Boolean) -> Unit,
    onEscape: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    val isEscapeDown = event.key == Key.Escape && event.type == KeyEventType.KeyDown
    if (isEscapeDown) onEscape()
    isEscapeDown
}
    .onFocusChanged { onFocusWithinChange(it.hasFocus) }
    .focusRequester(focusRequester)
    .focusable()

/** Requests root focus when [key] changes (content shown, next step), unless a field inside already has it. */
@Composable
internal fun RouteRootFocus(focusRequester: FocusRequester, key: Any, hasFocusWithin: () -> Boolean) {
    LaunchedEffect(key) { if (!hasFocusWithin()) focusRequester.requestFocus() }
}
