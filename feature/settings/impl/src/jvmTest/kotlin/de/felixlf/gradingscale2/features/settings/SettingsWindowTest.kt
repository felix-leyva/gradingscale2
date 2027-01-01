package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand.ChooseGradePercentage
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIModel
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SettingsWindowTest {
    private data class Window(val widthDp: Int, val heightDp: Int, val isDialog: Boolean)

    private val dialog = Window(1280, 800, isDialog = true)
    private val windows = listOf(dialog, Window(400, 900, isDialog = false))
    private val viewModel = SettingsViewModel(
        object : SettingsUIModel {
            override val scope = CoroutineScope(Job())
            override val uiState = MutableStateFlow(settingsPreviewState(ChosenGradePercentage.Middle))

            override fun sendCommand(command: SettingsCommand) {
                commands += command
            }
        },
    )
    private val commands = mutableListOf<SettingsCommand>()
    private var dismissals = 0
    private var isOpen by mutableStateOf(true)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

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
                                    accountRow = null,
                                    viewModel = viewModel,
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

    /** The window hands the stored option to its rows and their taps to the ViewModel. */
    @Test
    fun theOptionsAreConnected() = runDesktopComposeUiTest(width = dialog.widthDp, height = dialog.heightDp) {
        setContent { AppTheme { SettingsWindow(onDismiss = { dismissals++ }, accountRow = null, viewModel = viewModel) } }

        onNodeWithText("Middle").assertIsSelected()
        onNodeWithText("Highest percentage").performClick()

        onNodeWithText("2 decimals").assertIsSelected()
        onNodeWithText("Whole").performClick()

        assertEquals(
            listOf(ChooseGradePercentage(ChosenGradePercentage.Highest), SettingsCommand.ChooseDecimals(ShownDecimals.Whole)),
            commands.toList(),
        )
        assertEquals(0, dismissals)
    }

    /** What a tap on it closes is up to the app. */
    @Test
    fun theAccountRowStandsInTheWindow_andATapClosesNothingByItself() = windows.forEach { window ->
        var taps = 0
        runDesktopComposeUiTest(width = window.widthDp, height = window.heightDp) {
            setContent {
                AppTheme {
                    SettingsWindow(
                        onDismiss = { dismissals++ },
                        accountRow = { TextButton(onClick = { taps++ }) { Text("Account row") } },
                        viewModel = viewModel,
                    )
                }
            }
            onNodeWithText("Account row").performScrollTo().performClick()

            assertEquals(1, taps, "$window")
            assertEquals(0, dismissals, "$window")
        }
    }

    @Test
    fun closeDismissesOnce() = assertDismissedOnce(dialog) { onNodeWithText("Close").performClick() }
}
