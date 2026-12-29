package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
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

/** The window of a teacher who is signed in already. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SignedInWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private var dismissals = 0
    private var deletions = 0
    private var syncChanges = 0
    private val classIsBack = SyncNotice.ClassIsBack(
        id = 1,
        subject = RowKey(SyncCollectionType.Classes, persistentListOf("k")),
        device = null,
        className = "7b",
        evaluationName = "Reading test",
        wasDeletedHere = false,
    )

    private fun serviceFor(email: String?) = FakeAccountService(
        AccountSession.SignedIn(testAccount(email = email, provider = AccountProvider.Google), survivesRestart = true),
    )

    @Composable
    private fun Window(viewModel: SignInViewModel) = SignInWindow(
        onDismiss = { dismissals++ },
        onDeleteAccount = { deletions++ },
        onShowSyncChanges = { syncChanges++ },
        viewModel = viewModel,
    )

    private fun ComposeUiTest.showWindow(accountService: FakeAccountService) {
        val viewModel = signInViewModel(accountService)
        setContent { AppTheme { Window(viewModel) } }
        waitForIdle()
    }

    @Test
    fun signedInStep_namesTheAddressAndSaysWhatStays() = runComposeUiTest {
        showWindow(serviceFor("ana@example.com"))

        onNodeWithText("Signed in as ana@example.com").assertExists()
        onNodeWithText("Your data stays on this device.").assertExists()
        onNodeWithText("Sign out").assertIsEnabled()
        assertEquals(0, dismissals)
    }

    @Test
    fun signedInStep_withoutAnAddress_leavesTheSentenceOut() = runComposeUiTest {
        showWindow(serviceFor(email = null))

        onAllNodesWithText("Signed in as", substring = true).assertCountEquals(0)
        onNodeWithText("Sign out").assertIsEnabled()
    }

    @Test
    fun signedInStep_takesNoTapDuringTheCall_andADismissWaitsForIt() = runComposeUiTest {
        val accountService = serviceFor("ana@example.com")
        val gate = CompletableDeferred<Unit>().also { accountService.gate = it }
        showWindow(accountService)

        onNodeWithText("Sign out").performClick()
        waitForIdle()
        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertExists()
        onAllNodes(hasClickAction() and isEnabled()).assertCountEquals(0)

        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
        onNodeWithText("Account").assertDoesNotExist()
        assertEquals(0, dismissals)

        gate.complete(Unit)
        waitForIdle()
        assertEquals(AccountSession.SignedOut, accountService.session.value)
        assertEquals(1, dismissals)
    }

    @Test
    fun signedInStep_tellsThatSigningOutFailed() = runComposeUiTest {
        val accountService = serviceFor("ana@example.com").apply { signOutResult = AccountError.Unexpected("sign_out").left() }
        showWindow(accountService)

        onNodeWithText("Sign out").performClick()
        waitForIdle()

        onNodeWithText("Something went wrong. Try again.").assertExists()
        onNodeWithText("Signed in as ana@example.com").assertExists()
        assertEquals(0, dismissals)
    }

    @Test
    fun signedInStep_leadsToDeletingTheAccount_insteadOfADismissal() = runComposeUiTest {
        showWindow(serviceFor("ana@example.com"))

        onNodeWithText("Delete account and online copy…").performClick()
        waitForIdle()

        assertEquals(1, deletions)
        assertEquals(0, dismissals)
    }

    @Test
    fun signedInStep_leadsToWhatSyncChanged_onlyWhenSomethingIsListed() = runComposeUiTest {
        val syncNotices = FakeSyncNotices()
        val viewModel = signInViewModel(serviceFor("ana@example.com"), notices = syncNotices)
        setContent { AppTheme { Window(viewModel) } }
        waitForIdle()
        onNodeWithText("What sync changed").assertDoesNotExist()

        syncNotices.notices.value = persistentListOf(classIsBack)
        waitForIdle()
        onNodeWithText("What sync changed").performClick()
        waitForIdle()

        assertEquals(1, syncChanges)
        assertEquals(0, dismissals)
    }

    /** No window opens by itself for a teacher who closed this one; the next opening asks. */
    @Test
    fun aHalfDeletedAccountFoundBehindAClosedWindow_onlyDismisses() = runComposeUiTest {
        val accountService = FakeAccountService()
        val gate = CompletableDeferred<Unit>().also { accountService.gate = it }
        val halfDeleted = unfinishedAccount(removesLocalData = false, canCancel = false)
        val viewModel = signInViewModel(accountService, DeletionFakes(accountService).apply { unfinished = halfDeleted })
        setContent { AppTheme { Window(viewModel) } }
        viewModel.sendCommand(SignInCommand.ContinueWithEmail)
        viewModel.sendCommand(SignInCommand.SetEmail("ana@example.com"))
        viewModel.sendCommand(SignInCommand.SubmitSignIn("password1"))
        waitForIdle()

        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
        gate.complete(Unit)
        waitForIdle()

        assertEquals(1, dismissals)
        assertEquals(0, deletions)
    }
}
