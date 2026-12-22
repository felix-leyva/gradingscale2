package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RouteKeysTest {
    private var escapes = 0
    private val keysOutside = mutableListOf<Key>()
    private var step by mutableStateOf(0)

    @Test
    fun `Esc works without a click and fires once per press`() = runComposeUiTest {
        setContent { Route() }
        onNodeWithTag(ROOT).assertIsFocused()

        onNodeWithTag(ROOT).performKeyInput { keyDown(Key.Escape) }
        waitForIdle()
        assertEquals(1, escapes)

        onNodeWithTag(ROOT).performKeyInput { keyUp(Key.Escape) }
        waitForIdle()
        assertEquals(1, escapes)
    }

    @Test
    fun `Only the Esc press is kept from the platform's own back mapping`() = runComposeUiTest {
        setContent { Route() }

        press(ROOT, Key.Escape)
        press(ROOT, Key.A)

        assertEquals(1, escapes)
        assertEquals(listOf(Key.Escape, Key.A, Key.A), keysOutside, "Esc up, A down, A up")
    }

    @Test
    fun `Esc in a field reaches the route, and a new key leaves the field focused`() = runComposeUiTest {
        setContent { Route() }
        onNodeWithTag(FIELD).performClick()
        onNodeWithTag(FIELD).assertIsFocused()

        step = 1
        waitForIdle()
        onNodeWithTag(FIELD).assertIsFocused()

        press(FIELD, Key.Escape)
        assertEquals(1, escapes)
    }

    @Test
    fun `Esc reaches the route once even when the focused child consumes it`() = runComposeUiTest {
        setContent { Route(childModifier = Modifier.onKeyEvent { it.key == Key.Escape }) }
        onNodeWithTag(FIELD).performClick()
        onNodeWithTag(FIELD).assertIsFocused()

        press(FIELD, Key.Escape)

        assertEquals(1, escapes)
    }

    private fun ComposeUiTest.press(tag: String, key: Key) {
        onNodeWithTag(tag).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Composable
    private fun Route(childModifier: Modifier = Modifier) {
        val rootFocus = remember { FocusRequester() }
        var hasFocusWithin by remember { mutableStateOf(false) }
        RouteRootFocus(rootFocus, key = step, hasFocusWithin = { hasFocusWithin })
        Box(modifier = Modifier.onKeyEvent { keysOutside.add(it.key) }) {
            Box(
                modifier = Modifier
                    .testTag(ROOT)
                    .size(200.dp)
                    .routeEscapeKey(rootFocus, onFocusWithinChange = { hasFocusWithin = it }, onEscape = { escapes++ }),
            ) {
                BasicTextField(value = "", onValueChange = {}, modifier = childModifier.testTag(FIELD).size(50.dp))
            }
        }
    }

    private companion object {
        const val ROOT = "root"
        const val FIELD = "field"
    }
}
