package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.delete.signedInWith
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountWindow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val REMOVAL = "local removes=true"

/** The sheet stands after about 30 frames; the height it gets in the last of them is the one that Material drops. */
private const val FRAMES_OF_OPENING = 45
private const val SETTLING_MILLIS = 2_000L

/** The question is read while the sheet slides in, and gives it another height in any frame of the way. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeleteAccountWindowOpeningTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val service = signedInWith(AccountProvider.Google)
    private var backKey = DirectNavigationEventInput()
    private var dismissals = 0

    private fun forEveryFrameOfLoading(test: ComposeUiTest.(frame: Int) -> Unit) {
        for (frame in 0..FRAMES_OF_OPENING) {
            runDesktopComposeUiTest(width = 400, height = 800) {
                service.calls.clear()
                backKey = DirectNavigationEventInput()
                dismissals = 0
                val loading = CompletableDeferred<Unit>()
                val system = object : NavigationEventDispatcherOwner {
                    override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(backKey) }
                }
                val viewModel = deleteAccountViewModel(service, DeletionFakes(service).apply { checkGate = loading })
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f), LocalNavigationEventDispatcherOwner provides system) {
                        AppTheme {
                            DeleteAccountWindow(
                                onDismiss = { dismissals++ },
                                onSignIn = {},
                                leaveScreens = {},
                                viewModel = viewModel,
                            )
                        }
                    }
                }
                repeat(frame) { mainClock.advanceTimeByFrame() }
                loading.complete(Unit)
                test(frame)
            }
        }
    }

    /** Idle alone is not enough: a sheet is put right a moment after its last change. */
    private fun ComposeUiTest.settle() {
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        mainClock.autoAdvance = true
        waitForIdle()
    }

    @Test
    fun aSheetThatLoadsWhileItOpens_removesTheDataItWasAskedTo() = forEveryFrameOfLoading { frame ->
        settle()
        listOf("Remove it from this device too", "Confirm with Google and delete").forEach { text ->
            onNodeWithText(text).performScrollTo().performClick()
            waitForIdle()
        }

        assertEquals(REMOVAL, service.calls.last(), "loaded in frame $frame")
        onNodeWithText("Your account was deleted").assertExists()
        assertEquals(0, dismissals)
    }

    /** What puts a misplaced sheet right must not bring back one that is being closed. */
    @Test
    fun aSheetClosedWhileItOpens_staysClosed() = forEveryFrameOfLoading { frame ->
        mainClock.advanceTimeByFrame()
        runOnUiThread { backKey.backCompleted() }
        settle()

        assertEquals(1, dismissals, "loaded in frame $frame")
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).assertDoesNotExist()
    }
}
