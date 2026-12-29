package de.felixlf.gradingscale2.features.account

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.googleMethod
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIModelImpl
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.features.account.methods.SignInMethodsViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The sign-in window going on to the ways to sign in (#104). */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SignInMethodsWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val account = testAccount(provider = AccountProvider.Google)
    private val accountService = FakeAccountService(
        initial = AccountSession.SignedIn(account, survivesRestart = true),
        canSignInWithGoogle = true,
        canAddGoogle = true,
    ).apply { methods = persistentListOf(googleMethod) }
    private var dismissals = 0

    private fun ComposeUiTest.showWays() {
        showWindow()
        click("Ways to sign in")
    }

    private fun ComposeUiTest.showWindow() {
        val signIn = signInViewModel(accountService)
        val methods = SignInMethodsViewModel(
            SignInMethodsUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), accountService),
        )
        setContent {
            AppTheme {
                SignInWindow(
                    onDismiss = { dismissals++ },
                    onDeleteAccount = {},
                    onShowSyncChanges = {},
                    viewModel = signIn,
                    methodsViewModel = { methods },
                )
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.click(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.clickDescribed(description: String) {
        onNodeWithContentDescription(description).performClick()
        waitForIdle()
    }

    @Test
    fun aPasswordIsAdded_andThenEitherWayCanBeRemoved() = runComposeUiTest {
        showWays()
        onNodeWithContentDescription("Remove Google").assertDoesNotExist()

        clickDescribed("Add Email and password")
        onNode(hasSetTextAction()).performTextInput("password1")
        click("Add password")

        onNodeWithContentDescription("Remove Google").assertExists()
        clickDescribed("Remove Email and password")
        onNodeWithText("Remove Email and password?").assertExists()
        click("Remove")
        onNodeWithContentDescription("Add Email and password").assertExists()
        assertEquals(listOf("methods", "addPassword", "remove Password"), accountService.calls)
        assertEquals(0, dismissals)
    }

    @Test
    fun aTakenAddress_endsWithThePasswordOnTheGoogleAccount() = runComposeUiTest {
        accountService.session.value = AccountSession.SignedOut
        accountService.createResult = AccountError.EmailInUse.left()
        accountService.googleResult = account.right()
        showWindow()
        click("Continue with email")
        click("New here? Create an account")
        onAllNodes(hasSetTextAction())[0].performTextInput("teacher@example.com")
        onAllNodes(hasSetTextAction())[1].performTextInput("password1")
        click("Create account")

        onNodeWithText("You already have an account").assertExists()
        click("Continue with Google")

        onNodeWithText("Add email and password").assertExists()
        onNode(hasSetTextAction()).performTextInput("password2")
        click("Add password")
        onNodeWithContentDescription("Remove Email and password").assertExists()
        assertEquals(listOf("password1", "password2"), accountService.passwords)
        assertEquals(0, dismissals)
    }

    @Test
    fun done_closesTheWindow() = runComposeUiTest {
        showWays()

        click("Done")

        assertEquals(1, dismissals)
    }

    /** Desktop: a confirmation waits for the browser, and closing the window must end that wait. */
    @Test
    fun aDismissWhileTheBrowserWaits_cancelsTheWait() = runComposeUiTest {
        accountService.changeError = ChangeSignInError.NeedsFreshSignIn
        showWays()
        clickDescribed("Add Email and password")
        onNode(hasSetTextAction()).performTextInput("password1")
        click("Add password")
        val call = CompletableDeferred<Unit>().also { accountService.gate = it }
        click("Confirm with Google")
        accountService.browserSignIn.value = BrowserSignIn("47 82")
        waitForIdle()
        onNodeWithText("Finish signing in in your browser").assertExists()

        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()

        assertEquals("cancelBrowserSignIn", accountService.calls.last())
        accountService.browserSignIn.value = null
        call.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
    }

    /** This device offers only the proofs that work on it: here the account's own Google, and no password it lacks. */
    @Test
    fun aConfirmation_offersOnlyTheWaysTheAccountHas() = runComposeUiTest {
        accountService.changeError = ChangeSignInError.NeedsFreshSignIn
        showWays()
        clickDescribed("Add Email and password")
        onNode(hasSetTextAction()).performTextInput("password1")

        click("Add password")

        onNodeWithText("Confirm with Google").assertExists()
        onNodeWithText("Confirm with password").assertDoesNotExist()
        assertEquals(0, dismissals)
    }

    @Test
    fun aDismissDuringACall_waitsForIt() = runComposeUiTest {
        showWays()
        clickDescribed("Add Email and password")
        onNode(hasSetTextAction()).performTextInput("password1")
        val call = CompletableDeferred<Unit>().also { accountService.gate = it }
        click("Add password")

        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
        onNodeWithText("Add email and password").assertDoesNotExist()
        assertEquals(0, dismissals)

        call.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
    }
}
