package de.felixlf.gradingscale2.features.account

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModelImpl
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.theme.AppTheme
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
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SignInWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val accountService = FakeAccountService()
    private var dismissals = 0

    private fun ComposeUiTest.showWindow() {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val viewModel = SignInViewModel(SignInUIModelImpl(scope, accountService))
        setContent { AppTheme { SignInWindow(onDismiss = { dismissals++ }, viewModel = viewModel) } }
        waitForIdle()
    }

    private fun ComposeUiTest.openEmailSignIn() {
        showWindow()
        onNodeWithText("Continue with email").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.fill(field: Int, text: String) {
        onAllNodes(hasSetTextAction())[field].performTextInput(text)
        waitForIdle()
    }

    private fun ComposeUiTest.click(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    /** A click beside the dialog, which is its way out during a call. */
    private fun ComposeUiTest.clickScrim() {
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
    }

    private val isMasked = SemanticsMatcher.keyIsDefined(SemanticsProperties.Password)

    private fun ComposeUiTest.typedCharacters(field: Int): Int =
        onAllNodes(hasSetTextAction())[field].fetchSemanticsNode().config[SemanticsProperties.EditableText].length

    @Test
    fun fields_areNamedForScreenReaders_alsoWhenFilled() = runComposeUiTest {
        openEmailSignIn()
        fill(EMAIL, "who@example.com")
        fill(PASSWORD, "secret123")

        onNodeWithContentDescription("Email").assert(hasSetTextAction())
        onNodeWithContentDescription("Password").assert(hasSetTextAction())
    }

    @Test
    fun password_isMasked() = runComposeUiTest {
        openEmailSignIn()
        fill(PASSWORD, "secret123")

        onAllNodes(hasSetTextAction())[PASSWORD].assert(isMasked)
    }

    @Test
    fun password_doesNotSurviveAStepChange() = runComposeUiTest {
        openEmailSignIn()
        fill(EMAIL, "teacher@example.com")
        fill(PASSWORD, "secret123")

        click("New here? Create an account")

        assertEquals(0, typedCharacters(PASSWORD))
        assertEquals("teacher@example.com".length, typedCharacters(EMAIL))
    }

    @Test
    fun submit_passesTheTypedEmailAndPassword() = runComposeUiTest {
        openEmailSignIn()
        fill(EMAIL, "teacher@example.com")
        fill(PASSWORD, " secret123 ")

        click("Sign in")

        assertEquals(listOf("signIn teacher@example.com"), accountService.calls)
        assertEquals(listOf(" secret123 "), accountService.passwords)
        assertEquals(1, dismissals)
    }

    @Test
    fun whileACallRuns_fieldsAndButtonsTakeNoInput() = runComposeUiTest {
        accountService.gate = CompletableDeferred()
        openEmailSignIn()
        fill(EMAIL, "teacher@example.com")
        fill(PASSWORD, "secret123")

        click("Sign in")

        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertExists()
        onNodeWithText("Forgot password?").assertIsNotEnabled()
        onNodeWithText("New here? Create an account").assertIsNotEnabled()
        onAllNodes(hasSetTextAction()).assertCountEquals(0)
        assertEquals(0, dismissals)
    }

    @Test
    fun dismissDuringSignIn_hidesAtOnce_andAnswersOnceAfterTheCall() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>().also { accountService.gate = it }
        openEmailSignIn()
        fill(EMAIL, "teacher@example.com")
        fill(PASSWORD, "secret123")
        click("Sign in")

        clickScrim()

        onNodeWithText("Continue with email").assertDoesNotExist()
        assertEquals(0, dismissals)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
        assertTrue(accountService.session.value.toString().startsWith("SignedIn"), "the call was not cancelled")
    }

    @Test
    fun dismissDuringCreate_stillSendsTheMail_beforeAnswering() = runComposeUiTest {
        val create = CompletableDeferred<Unit>().also { accountService.gate = it }
        openEmailSignIn()
        click("New here? Create an account")
        fill(EMAIL, "new@example.com")
        fill(PASSWORD, "secret123")
        click("Create account")
        clickScrim()

        val mail = CompletableDeferred<Unit>().also { accountService.gate = it }
        create.complete(Unit)
        waitForIdle()
        assertEquals(listOf("create new@example.com", "mail"), accountService.calls)
        assertEquals(0, dismissals)

        mail.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
    }

    @Test
    fun dismissWithoutACall_answersOnce() = runComposeUiTest {
        showWindow()

        click("Not now")

        assertEquals(1, dismissals)
        onNodeWithText("Sync your devices").assertDoesNotExist()
    }

    private companion object {
        const val EMAIL = 0
        const val PASSWORD = 1
    }
}
