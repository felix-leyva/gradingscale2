package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner

/**
 * Back of the phone, and Esc of the desktop. The desktop window turns an Esc that no screen has taken into Back; the test
 * window has no such rule, so it is repeated here.
 */
@OptIn(ExperimentalTestApi::class)
internal class TestSystemKeys : NavigationEventDispatcherOwner {
    private val backInput = DirectNavigationEventInput()
    private var isEscapeSeen = false
    private var isEscapeOpen = false

    /** Back that no screen takes: the system leaves the app. */
    var leftAppCount = 0
        private set

    override val navigationEventDispatcher = NavigationEventDispatcher { leftAppCount++ }.apply { addInput(backInput) }

    /** Around the whole app: sees every key on its way in, and on its way out only what no screen has taken. */
    val keyEvents: Modifier = Modifier
        .onPreviewKeyEvent { event -> false.also { if (event.isEscapeDown) isEscapeSeen = true } }
        .onKeyEvent { event -> false.also { if (event.isEscapeDown) isEscapeOpen = true } }

    private val KeyEvent.isEscapeDown: Boolean get() = key == Key.Escape && type == KeyEventType.KeyDown

    fun ComposeUiTest.pressBack() {
        runOnIdle { backInput.backCompleted() }
        waitForIdle()
    }

    /** True when a screen took the key itself. Without a focused element no screen gets it. */
    fun ComposeUiTest.pressEscape(): Boolean {
        isEscapeSeen = false
        isEscapeOpen = false
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        val isTaken = isEscapeSeen && !isEscapeOpen
        if (!isTaken) pressBack()
        return isTaken
    }
}
