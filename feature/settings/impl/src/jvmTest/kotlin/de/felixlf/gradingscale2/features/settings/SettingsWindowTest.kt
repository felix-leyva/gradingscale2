package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SettingsWindowTest {
    private data class Window(val widthDp: Int, val heightDp: Int, val isDialog: Boolean)

    private val dialog = Window(1280, 800, isDialog = true)
    private val windows = listOf(dialog, Window(400, 900, isDialog = false))
    private var dismissals = 0
    private var isOpen by mutableStateOf(true)

    private fun assertDismissedOnce(window: Window, close: ComposeUiTest.(back: DirectNavigationEventInput) -> Unit) {
        dismissals = 0
        isOpen = true
        val back = DirectNavigationEventInput()
        val system = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(back) }
        }
        runDesktopComposeUiTest(width = window.widthDp, height = window.heightDp) {
            setContent {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides system) {
                    AppTheme {
                        Box(Modifier.fillMaxSize()) {
                            if (isOpen) {
                                SettingsWindow(
                                    onDismiss = {
                                        dismissals++
                                        isOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
            waitForIdle()
            onNodeWithText("Version ${BuildConfigs.VERSION_NAME}").assertExists()
            assertEquals(0, dismissals)

            close(back)
            waitForIdle()

            assertEquals(1, dismissals, "$window")
            onNodeWithText("Settings").assertDoesNotExist()
        }
    }

    @Test
    fun aTapBesideItDismissesOnce() = windows.forEach { window ->
        assertDismissedOnce(window) { onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) } }
    }

    /** Also Esc: the desktop window turns it into Back. */
    @Test
    fun backDismissesOnce() = windows.forEach { window ->
        assertDismissedOnce(window) { back -> runOnUiThread { back.backCompleted() } }
    }

    @Test
    fun closeDismissesOnce() = assertDismissedOnce(dialog) { onNodeWithText("Close").performClick() }
}
