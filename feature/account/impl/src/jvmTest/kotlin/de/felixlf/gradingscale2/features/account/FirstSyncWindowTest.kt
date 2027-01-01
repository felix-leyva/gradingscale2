package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipeDown
import de.felixlf.gradingscale2.entities.features.account.setup.FakeSyncSetup
import de.felixlf.gradingscale2.entities.features.account.setup.asksBoth
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.features.account.setup.FirstSyncWindow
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

private const val TITLE = "Your account already has data"
private const val TERMS_TITLE = "Students’ data"

/** The window on its real sheet: what reaches the engine, and when. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class FirstSyncWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val setup = FakeSyncSetup().apply { state.value = asksBoth }
    private val screensClosed = CompletableDeferred<Unit>()
    private var isAllowed by mutableStateOf(true)
    private val showings = mutableListOf<Boolean>()

    private val viewModel = firstSyncViewModel(setup)

    private fun run(test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 400, height = 800) {
        setContent {
            AppTheme {
                FirstSyncWindow(
                    isAllowed = isAllowed,
                    isAccountWindowOpen = !isAllowed,
                    leaveScreens = { screensClosed.await() },
                    onShowingChange = { showings += it },
                    viewModel = viewModel,
                )
            }
        }
        waitForIdle()
        test()
    }

    /** Another window that opens by itself waits for this one. */
    @Test
    fun itTellsWhetherItIsOnScreen() = run {
        assertEquals(listOf(true), showings)
        isAllowed = false
        waitForIdle()
        assertEquals(listOf(true, false), showings)
    }

    @Test
    fun theAnswerIsSentOnlyAfterTheScreensHaveClosed() = run {
        onNodeWithText("Continue").performScrollTo().performClick()
        waitForIdle()
        assertEquals(emptyList<String>(), setup.calls)

        screensClosed.complete(Unit)
        waitForIdle()

        assertEquals(listOf("combine"), setup.calls)
    }

    @Test
    fun anotherAccountWindowHidesTheQuestionUntilItCloses() = run {
        isAllowed = false
        waitForIdle()
        onNodeWithText(TITLE).assertDoesNotExist()

        isAllowed = true
        waitForIdle()

        onNodeWithText(TITLE).assertExists()
    }

    /** Swiping the terms away is "Not now": the teacher stays signed in, and the sign-out of this test would fail. */
    @Test
    fun theTermsSwipedAwayComeBackAfterAnAccountWindow() = run {
        setup.state.value = SyncSetupState.Asks(SyncSetupQuestion.AcceptTerms("uid-1"))
        waitForIdle()

        onNodeWithText(TERMS_TITLE).performScrollTo().performTouchInput { swipeDown(endY = 2_000f, durationMillis = 100) }
        waitForIdle()
        onNodeWithText(TERMS_TITLE).assertDoesNotExist()
        assertEquals(emptyList<String>(), setup.calls)

        isAllowed = false
        waitForIdle()
        isAllowed = true
        waitForIdle()
        onNodeWithText(TERMS_TITLE).assertIsDisplayed()
    }

    @Test
    fun aSheetSwipedAwayWhileTheAnswerRunsComesBack() = run {
        setup.gate = CompletableDeferred()
        screensClosed.complete(Unit)
        onNodeWithText("Continue").performScrollTo().performClick()
        waitForIdle()
        setup.state.value = SyncSetupState.Looking

        onNodeWithText(TITLE).performScrollTo().performTouchInput { swipeDown(endY = 2_000f, durationMillis = 100) }
        waitForIdle()

        onNodeWithText(TITLE).assertIsDisplayed()
    }
}
