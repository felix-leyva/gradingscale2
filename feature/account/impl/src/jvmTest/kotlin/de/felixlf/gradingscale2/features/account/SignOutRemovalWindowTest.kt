package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import de.felixlf.gradingscale2.features.account.panel.AccountPanelWindow
import de.felixlf.gradingscale2.features.account.panel.PanelLinks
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

private const val REMOVE = "Remove it from this device"
private const val ANYWAY = "Sign out and remove it anyway"
private const val CALCULATOR = "The weighted calculator is not synced. If you remove the data, it does not come back."

/** The real sheet around a sign-out with "Remove". */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SignOutRemovalWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val service = FakeAccountService(AccountSession.SignedIn(testAccount(), survivesRestart = true))
    private val sync = FakeSyncService()
    private val signOuts = mutableListOf<SignOutData>()
    private var result: Either<SignOutProblem, SignOutResult> = SignOutResult.Done.right()
    private var gate = CompletableDeferred(Unit)
    private var screensClosed = CompletableDeferred(Unit)
    private var isOpen by mutableStateOf(true)
    private var dismissals = 0

    private fun ComposeUiTest.askToSignOut() {
        val viewModel = panelViewModel(service, sync = sync, signOut = { data ->
            signOuts += data
            gate.await()
            result.onRight { service.session.value = AccountSession.SignedOut }
        })
        setContent {
            AppTheme {
                if (isOpen) {
                    AccountPanelWindow(
                        railWidth = null,
                        onDismiss = {
                            dismissals++
                            isOpen = false
                        },
                        links = PanelLinks(),
                        leaveScreens = { screensClosed.await() },
                        viewModel = viewModel,
                    )
                }
            }
        }
        waitForIdle()
        tap("Sign out of this device")
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.remove() {
        tap(REMOVE)
        tap("Sign out")
    }

    private fun ComposeUiTest.tapBeside() = onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }

    private fun removalOf(loss: SignOutLoss = SignOutLoss()): SignOutData = SignOutData.Remove(loss)

    @Test
    fun keepIsPreselected_andTheCalculatorIsNamedBeforeTheChoice() = runComposeUiTest {
        askToSignOut()

        onNodeWithText("Keep the data on this device").assertIsSelected()
        onNodeWithText(REMOVE).assertIsNotSelected()
        onNodeWithText(CALCULATOR).assertExists()
        onNodeWithText("synced yet", substring = true).assertDoesNotExist()
    }

    @Test
    fun theAmberSentence_countsAndFollowsTheChoice() = runComposeUiTest {
        sync.status.value = sync.status.value.copy(waitingChanges = 1)
        askToSignOut()
        onNodeWithText("1 change has not synced yet. If you sign out now, it stays only on this device.").assertExists()

        sync.status.value = sync.status.value.copy(waitingChanges = 5)
        waitForIdle()
        onNodeWithText("5 changes have not synced yet. If you sign out now, they stay only on this device.").assertExists()

        tap(REMOVE)
        onNodeWithText("they stay only on this device", substring = true).assertDoesNotExist()
        onNodeWithText("you are asked again before anything is removed", substring = true).assertExists()
    }

    @Test
    fun removing_waitsForTheScreensAndCloses() = runComposeUiTest {
        screensClosed = CompletableDeferred()
        askToSignOut()
        remove()
        assertEquals(emptyList(), signOuts)

        screensClosed.complete(Unit)
        waitForIdle()

        assertEquals(listOf(removalOf()), signOuts)
        assertEquals(1, dismissals)
    }

    /** The screens are closed in every frame of the way out in turn: the sheet asks to be dismissed only after it has slid out. */
    @Test
    fun aSheetOnItsWayOut_removesNothing() {
        for (frame in 0..14) {
            runComposeUiTest {
                signOuts.clear()
                dismissals = 0
                isOpen = true
                screensClosed = CompletableDeferred()
                service.session.value = AccountSession.SignedIn(testAccount(), survivesRestart = true)
                askToSignOut()
                remove()
                mainClock.autoAdvance = false
                tapBeside()
                repeat(frame) { mainClock.advanceTimeByFrame() }
                screensClosed.complete(Unit)
                mainClock.advanceTimeByFrame()
                mainClock.autoAdvance = true
                waitForIdle()

                assertEquals(emptyList(), signOuts, "removed in frame $frame")
                assertEquals(1, dismissals, "frame $frame")
            }
        }
    }

    /** Nobody knows what the finger will do, so nothing is removed; but the teacher must be able to go on. */
    @Test
    fun aSheetHeldForTooLong_removesNothingAndAsksAgain() = runComposeUiTest {
        screensClosed = CompletableDeferred()
        askToSignOut()
        remove()
        mainClock.autoAdvance = false
        val sheet = onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Bottom Sheet"))
        sheet.performTouchInput {
            down(topCenter + Offset(0f, 8f))
            repeat(2) { moveBy(Offset(0f, 22f)) }
        }
        screensClosed.complete(Unit)
        mainClock.advanceTimeBy(6_000)
        sheet.performTouchInput {
            advanceEventTime(500)
            up()
        }
        mainClock.autoAdvance = true
        waitForIdle()

        assertEquals(emptyList(), signOuts)
        assertEquals(0, dismissals)
        tap("Sign out")
        assertEquals(listOf(removalOf()), signOuts)
    }

    @Test
    fun whatWouldBeLost_isNamedPartByPart_andOnlyThenRemoved() = runComposeUiTest {
        val loss = SignOutLoss(unsentChanges = 5, isServerUnchecked = true, hasOldAppData = true)
        result = SignOutProblem.MayLose(loss).left()
        askToSignOut()
        remove()

        listOf("5 changes exist only on this device", "may be the last copy", "of the previous app")
            .forEach { onNodeWithText(it, substring = true).assertExists() }
        result = SignOutResult.Done.right()
        mainClock.advanceTimeBy(600)
        tap(ANYWAY)

        assertEquals(listOf(removalOf(), removalOf(loss)), signOuts)
        assertEquals(1, dismissals)
    }

    @Test
    fun onlyThePartsOfTheLoss_areNamed() = runComposeUiTest {
        result = SignOutProblem.MayLose(SignOutLoss(unsentChanges = 1)).left()
        askToSignOut()
        remove()

        onNodeWithText("1 change exists only on this device", substring = true).assertExists()
        onNodeWithText("may be the last copy", substring = true).assertDoesNotExist()
        onNodeWithText("of the previous app", substring = true).assertDoesNotExist()
    }

    /** The question appears by itself, maybe under a finger. */
    @Test
    fun theLastButton_takesNoTapAtOnce() = runComposeUiTest {
        gate = CompletableDeferred()
        result = SignOutProblem.MayLose(SignOutLoss(unsentChanges = 1)).left()
        askToSignOut()
        remove()
        mainClock.autoAdvance = false
        gate.complete(Unit)
        repeat(3) { mainClock.advanceTimeByFrame() }
        onNodeWithText(ANYWAY).performClick()
        mainClock.autoAdvance = true
        waitForIdle()

        assertEquals(listOf(removalOf()), signOuts)
    }

    @Test
    fun closedDuringTheCall_itComesBackWithTheQuestion_andCanThenBeClosed() = runComposeUiTest {
        gate = CompletableDeferred()
        result = SignOutProblem.MayLose(SignOutLoss(unsentChanges = 1)).left()
        askToSignOut()
        remove()
        tapBeside()
        waitForIdle()
        onNode(isDialog()).assertDoesNotExist()
        assertEquals(0, dismissals)

        gate.complete(Unit)
        waitForIdle()
        onNodeWithText("Some data may be lost for good").assertExists()
        assertEquals(0, dismissals)

        tapBeside()
        waitForIdle()
        assertEquals(1, dismissals)
        assertEquals(listOf(removalOf()), signOuts)
    }

    @Test
    fun withoutAnOnlineCopy_onlyKeepingIsLeft() = runComposeUiTest {
        result = SignOutProblem.NotOnServer.left()
        askToSignOut()
        remove()

        onNodeWithText("Your account no longer has this data online.", substring = true).assertExists()
        onNodeWithText(ANYWAY).assertDoesNotExist()
        onNodeWithText("Sign out and keep the data").assertExists()
    }

    @Test
    fun dataThatIsStillHere_isSaidAfterTheSignOut() = runComposeUiTest {
        result = SignOutResult.DataKept.right()
        askToSignOut()
        remove()

        onNodeWithText("You are signed out, but the data is still here").assertExists()
        assertEquals(0, dismissals)
        tap("Done")
        assertEquals(1, dismissals)
    }
}
