package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.features.account.signin.SignInContent
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.PRIVACY_POLICY_URL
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

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SignInWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private var accountService = FakeAccountService()
    private var dismissals = 0
    private var deletions = 0
    private var settings = 0
    private var sharedItems = 0
    private var offersSharedItems = false

    @Composable
    private fun Window(viewModel: SignInViewModel) = SignInWindow(
        onDismiss = { dismissals++ },
        onDeleteAccount = { deletions++ },
        onSettings = { settings++ },
        onMySharedItems = if (offersSharedItems) ({ sharedItems++ }) else null,
        viewModel = viewModel,
    )

    private fun ComposeUiTest.showWindow() {
        val viewModel = signInViewModel(accountService)
        setContent { AppTheme { Window(viewModel) } }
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

    /** The body without its dialog: a dialog brings its own [UriHandler], so a test cannot watch it through the window. */
    @Test
    fun firstStep_saysFrom18_andOpensThePrivacyPolicy() = runComposeUiTest {
        val opened = mutableListOf<String>()
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                AppTheme { SignInContent(uiState = SignInUIState(step = SignInStep.Providers), password = TextFieldState()) }
            }
        }

        onNodeWithText("An account needs you to be at least 18.").assertExists()
        onNodeWithText("Privacy policy").performScrollTo()
        click("Privacy policy")

        assertEquals(listOf(PRIVACY_POLICY_URL), opened)
    }

    @Test
    fun createAfterAnExpiredSession_saysFrom18_thoughTheFirstStepWasSkipped() = runComposeUiTest {
        accountService = FakeAccountService(AccountSession.SignInExpired(testAccount()))
        showWindow()

        click("New here? Create an account")

        onNodeWithText("An account needs you to be at least 18.").assertExists()
        onNodeWithText("Privacy policy").assertExists()
    }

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

    @Test
    fun withoutSharing_noSharedItemsAreOffered() = runComposeUiTest {
        showWindow()

        onNodeWithText("My shared items").assertDoesNotExist()
    }

    @Test
    fun mySharedItems_takesThePlaceOfADismissal() = runComposeUiTest {
        offersSharedItems = true
        showWindow()

        click("My shared items")

        assertEquals(1, sharedItems)
        assertEquals(0, dismissals)
    }

    private fun useUnconfirmedAddress() {
        accountService = FakeAccountService(AccountSession.SignedIn(testAccount(isEmailConfirmed = false), survivesRestart = true))
    }

    private fun ComposeUiTest.tapSettings() {
        onNodeWithText("Settings").performScrollTo()
        click("Settings")
    }

    @Test
    fun settings_takeThePlaceOfADismissal() = runComposeUiTest {
        showWindow()

        tapSettings()

        assertEquals(1, settings)
        assertEquals(0, dismissals)
    }

    /** The account button always leads here until the address is confirmed, so a wide window has no other way to the settings. */
    @Test
    fun settings_areOfferedWhileTheAddressIsNotConfirmed() = runComposeUiTest {
        useUnconfirmedAddress()
        showWindow()
        onNodeWithText("Check your inbox").assertExists()

        tapSettings()

        assertEquals(1, settings)
        assertEquals(0, dismissals)
        assertEquals(0, deletions)
    }

    @Test
    fun settings_areNotInTheEmailForm() = runComposeUiTest {
        openEmailSignIn()

        onNodeWithText("Sign in").assertExists()
        onNodeWithText("Settings").assertDoesNotExist()
    }

    /** Leaving would cut the call off. */
    @Test
    fun settings_areOffWhileACallRuns() {
        useGoogle()
        assertSettingsOffAfter("Continue with Google")
        useUnconfirmedAddress()
        assertSettingsOffAfter("Send it again")
    }

    private fun assertSettingsOffAfter(button: String) = runComposeUiTest {
        val call = CompletableDeferred<Unit>().also { accountService.gate = it }
        accountService.googleResult = ProviderSignInError.Cancelled.left()
        showWindow()
        onNodeWithText("Settings").assertIsEnabled()

        onNodeWithText(button).performScrollTo()
        click(button)

        onNodeWithText("Settings").assertIsNotEnabled()
        tapSettings()
        assertEquals(0, settings)

        call.complete(Unit)
        waitForIdle()
        onNodeWithText("Settings").assertIsEnabled()
    }

    private fun useGoogle() {
        accountService = FakeAccountService(canSignInWithGoogle = true)
    }

    @Test
    fun withoutGoogle_onlyEmailIsOffered() = runComposeUiTest {
        showWindow()

        onNodeWithText("Continue with email").assertIsEnabled()
        onNodeWithText("Continue with Google").assertDoesNotExist()
        onNodeWithText("Already signed in on another device?").assertDoesNotExist()
        click("Continue with email")
        onNodeWithText("Other ways to sign in").assertDoesNotExist()
        click("New here? Create an account")
        onNodeWithText("Other ways to sign in").assertDoesNotExist()
    }

    @Test
    fun google_isOffered_andATapSignsIn() = runComposeUiTest {
        useGoogle()
        showWindow()
        onNodeWithText("Already signed in on another device?").assertExists()
        onAllNodesWithText("Apple", substring = true).assertCountEquals(0)

        click("Continue with Google")

        assertEquals(listOf("google"), accountService.calls)
        assertEquals(1, dismissals)
    }

    @Test
    fun whileGoogleIsOpen_onlyNotNowTakesATap() = runComposeUiTest {
        useGoogle()
        val dialog = CompletableDeferred<Unit>().also { accountService.gate = it }
        showWindow()

        click("Continue with Google")

        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertExists()
        onNodeWithText("Continue with Google").assertDoesNotExist()
        onNodeWithText("Continue with email").assertIsNotEnabled()
        click("Not now")
        onNodeWithText("Sync your devices").assertDoesNotExist()
        assertEquals(0, dismissals)

        dialog.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
    }

    @Test
    fun googleErrors_areAnnouncedOnTheFirstScreen() = runComposeUiTest {
        useGoogle()
        showWindow()
        mapOf(
            ProviderSignInError.PopupBlocked to "The sign-in window did not open.",
            ProviderSignInError.Failed(AccountError.Offline) to "No internet connection.",
            ProviderSignInError.BrowserNotOpened to "Your browser could not be opened.",
            ProviderSignInError.BrowserTimedOut to "The browser did not answer in time.",
        ).forEach { (error, text) ->
            accountService.googleResult = error.left()
            click("Continue with Google")
            onNodeWithText(text, substring = true).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        }

        accountService.googleResult = ProviderSignInError.Cancelled.left()
        click("Continue with Google")
        onNodeWithText("No internet connection.", substring = true).assertDoesNotExist()
        onNodeWithText("Continue with Google").assertIsEnabled()
        assertEquals(0, dismissals)
    }

    @Test
    fun emailForms_leadBackToGoogle() = runComposeUiTest {
        useGoogle()
        openEmailSignIn()
        click("New here? Create an account")

        click("Other ways to sign in")
        click("Continue with email")
        click("Other ways to sign in")

        onNodeWithText("Continue with Google").assertIsEnabled()
    }

    /** Desktop: the answer comes from the browser, so the window offers only the ways to get it or to give up. */
    private fun ComposeUiTest.waitForBrowser(): CompletableDeferred<Unit> {
        useGoogle()
        val browser = CompletableDeferred<Unit>().also { accountService.gate = it }
        accountService.googleResult = ProviderSignInError.Cancelled.left()
        showWindow()
        click("Continue with Google")
        return browser
    }

    @Test
    fun browserWait_showsTheCodeAndOnlyItsOwnActions() = runComposeUiTest {
        val browser = waitForBrowser()

        accountService.browserSignIn.value = BrowserSignIn("47 82")
        waitForIdle()

        onNodeWithText("Finish signing in in your browser").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        onNode(hasText("Code") and hasText("47 82")).assertExists()
        onNodeWithText("Continue with email").assertDoesNotExist()
        click("Open the page again")
        click("Cancel")
        assertEquals(listOf("google", "openBrowserAgain", "cancelBrowserSignIn"), accountService.calls)

        accountService.browserSignIn.value = null
        browser.complete(Unit)
        waitForIdle()
        onNodeWithText("Continue with Google").assertIsEnabled()
        assertEquals(0, dismissals)
    }

    @Test
    fun closingWhileTheBrowserWaits_cancelsTheWait() = runComposeUiTest {
        val browser = waitForBrowser()
        accountService.browserSignIn.value = BrowserSignIn("47 82")
        waitForIdle()

        clickScrim()

        onNodeWithText("Finish signing in in your browser").assertDoesNotExist()
        assertEquals(listOf("google", "cancelBrowserSignIn"), accountService.calls)
        accountService.browserSignIn.value = null
        browser.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
    }

    /** The key and the listener take a moment: a close in that gap must still end the wait which follows. */
    @Test
    fun closingBeforeTheCodeShows_cancelsTheWaitWhenItStarts() = runComposeUiTest {
        val browser = waitForBrowser()
        click("Not now")
        assertEquals(listOf("google"), accountService.calls)

        accountService.browserSignIn.value = BrowserSignIn("47 82")
        waitForIdle()

        assertEquals(listOf("google", "cancelBrowserSignIn"), accountService.calls)
        accountService.browserSignIn.value = null
        browser.complete(Unit)
        waitForIdle()
        assertEquals(1, dismissals)
    }

    private companion object {
        const val EMAIL = 0
        const val PASSWORD = 1
    }
}
