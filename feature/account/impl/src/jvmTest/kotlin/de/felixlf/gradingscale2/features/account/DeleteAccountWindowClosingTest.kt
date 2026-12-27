package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.delete.signedInWith
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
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
import kotlin.test.assertTrue

private const val REMOVAL = "local removes=true"

/** Enough to see the whole way out of the sheet: it is gone after about ten frames. */
private const val FRAMES_OF_CLOSING = 14

/** Beyond the touch slop of 18 dp, but far from the 56 dp more after which Material lets the sheet go. */
private const val SHORT_DRAG = 45f

/** Longer than the window waits for a sheet that neither closes nor comes back. */
private const val TOO_LONG_MILLIS = 6_000L

/** The real sheet asks to be dismissed only after it has slid out; what happens on the way must not remove anything. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeleteAccountWindowClosingTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val service = signedInWith(AccountProvider.Google)
    private val deletion = DeletionFakes(service)
    private var screensClosed = CompletableDeferred<Unit>()
    private var backKey = DirectNavigationEventInput()
    private var dismissals = 0

    /** Up to the moment in which the account is deleted and the screens underneath are closing. The clock then stands still. */
    private fun runWhileScreensClose(test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 400, height = 800) {
        service.calls.clear()
        screensClosed = CompletableDeferred()
        backKey = DirectNavigationEventInput()
        dismissals = 0
        val system = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(backKey) }
        }
        val viewModel = deleteAccountViewModel(service, deletion)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalNavigationEventDispatcherOwner provides system) {
                AppTheme {
                    DeleteAccountWindow(
                        onDismiss = { dismissals++ },
                        onSignIn = {},
                        leaveScreens = { screensClosed.await() },
                        viewModel = viewModel,
                    )
                }
            }
        }
        listOf("Remove it from this device too", "Confirm with Google and delete").forEach { text ->
            waitForIdle()
            onNodeWithText(text).performScrollTo().performClick()
        }
        waitForIdle()
        assertEquals("delete removes=true proof=google", service.calls.last())
        mainClock.autoAdvance = false
        test()
    }

    private fun ComposeUiTest.sheet(): SemanticsNodeInteraction =
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Bottom Sheet"))

    private fun ComposeUiTest.sheetTop() = sheet().fetchSemanticsNode().positionInRoot.y

    private fun ComposeUiTest.frames(count: Int) = repeat(count) { mainClock.advanceTimeByFrame() }

    private fun ComposeUiTest.finishClosing() {
        mainClock.autoAdvance = true
        waitForIdle()
    }

    /** The screens are closed in every frame of the way out in turn, because the gaps are single frames. */
    private fun assertNothingIsRemovedOnTheWayOut(close: ComposeUiTest.() -> Unit) {
        var framesSeenMoving = 0
        for (frame in 0..FRAMES_OF_CLOSING) {
            runWhileScreensClose {
                val openTop = sheetTop()
                close()
                frames(frame)
                val isOnItsWay = dismissals == 0 && sheetTop() > openTop
                screensClosed.complete(Unit)
                frames(1)
                if (isOnItsWay) framesSeenMoving++
                assertTrue(REMOVAL !in service.calls, "removed in frame $frame")

                finishClosing()
                assertTrue(REMOVAL !in service.calls, "removed after frame $frame")
                assertEquals(1, dismissals)
            }
        }
        assertTrue(framesSeenMoving >= 3, "The sheet must have been caught on its way out, was $framesSeenMoving times")
    }

    @Test
    fun aTapBesideTheSheet_removesNothingWhileItSlidesOut() =
        assertNothingIsRemovedOnTheWayOut { onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) } }

    @Test
    fun back_removesNothingWhileTheSheetSlidesOut() =
        assertNothingIsRemovedOnTheWayOut { runOnUiThread { backKey.backCompleted() } }

    @Test
    fun aSwipeDown_removesNothingWhileTheSheetSlidesOut() = assertNothingIsRemovedOnTheWayOut {
        sheet().performTouchInput {
            down(topCenter + Offset(0f, 8f))
            repeat(4) { moveBy(Offset(0f, 60f)) }
            up()
        }
    }

    /** Too short to count by its length; only its speed closes the sheet, which nobody knows before the finger is lifted. */
    @Test
    fun aShortFlick_removesNothingWhileTheFingerIsDown() = runWhileScreensClose {
        sheet().performTouchInput {
            down(topCenter + Offset(0f, 8f))
            repeat(2) { moveBy(Offset(0f, 12f)) }
        }
        screensClosed.complete(Unit)
        frames(1)
        assertTrue(REMOVAL !in service.calls)

        sheet().performTouchInput {
            repeat(3) { moveBy(Offset(0f, 14f)) }
            up()
        }
        finishClosing()

        assertTrue(REMOVAL !in service.calls)
        assertEquals(1, dismissals)
    }

    @Test
    fun aSwipeThatReturns_goesOnAsIfNothingHappened() = runWhileScreensClose {
        val openTop = sheetTop()
        sheet().performTouchInput {
            down(topCenter + Offset(0f, 8f))
            repeat(2) { moveBy(Offset(0f, SHORT_DRAG / 2)) }
        }
        screensClosed.complete(Unit)
        frames(FRAMES_OF_CLOSING)
        assertTrue(sheetTop() > openTop)
        assertTrue(REMOVAL !in service.calls)

        sheet().performTouchInput {
            advanceEventTime(500)
            up()
        }
        finishClosing()

        assertRemovedAndTold()
    }

    /** Caught by the finger on its way out and pushed back: the teacher did not close the window. */
    @Test
    fun aSheetCaughtOnItsWayOut_goesOnAfterItIsBack() = runWhileScreensClose {
        val openTop = sheetTop()
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        while (sheetTop() <= openTop) frames(1)
        screensClosed.complete(Unit)
        sheet().performTouchInput { down(topCenter + Offset(0f, 8f)) }
        frames(1)
        assertTrue(REMOVAL !in service.calls)
        sheet().performTouchInput {
            repeat(4) { moveBy(Offset(0f, -60f)) }
            up()
        }
        finishClosing()

        assertRemovedAndTold()
    }

    /** Nobody knows what the finger will do, so nothing is removed; but the teacher must be able to go on. */
    @Test
    fun aSheetHeldForTooLong_removesNothingAndAsksAgain() = runWhileScreensClose {
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")
        service.session.value = AccountSession.SignedOut
        sheet().performTouchInput {
            down(topCenter + Offset(0f, 8f))
            repeat(2) { moveBy(Offset(0f, SHORT_DRAG / 2)) }
        }
        screensClosed.complete(Unit)
        mainClock.advanceTimeBy(TOO_LONG_MILLIS)
        sheet().performTouchInput {
            advanceEventTime(500)
            up()
        }
        finishClosing()
        assertTrue(REMOVAL !in service.calls)
        assertEquals(0, dismissals)

        onNodeWithText("Remove from this device").performScrollTo().performClick()
        finishClosing()
        assertEquals(REMOVAL, service.calls.last())
    }

    @Test
    fun aSheetThatStandsStill_isNotWaitedFor() = runWhileScreensClose {
        screensClosed.complete(Unit)
        finishClosing()

        assertRemovedAndTold()
    }

    private fun ComposeUiTest.assertRemovedAndTold() {
        assertEquals(REMOVAL, service.calls.last())
        assertEquals(0, dismissals)
        onNodeWithText("Your account was deleted").assertExists()
    }
}
