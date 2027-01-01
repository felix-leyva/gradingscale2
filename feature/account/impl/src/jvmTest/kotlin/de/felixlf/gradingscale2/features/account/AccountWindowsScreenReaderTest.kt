package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.setAsideGrade
import de.felixlf.gradingscale2.entities.features.account.delete.signedInWith
import de.felixlf.gradingscale2.entities.features.account.setup.FakeSyncSetup
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModelImpl
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountWindow
import de.felixlf.gradingscale2.features.account.setup.FirstSyncWindow
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesViewModel
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesWindow
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalIsScreenReaderOn
import kotlinx.collections.immutable.persistentListOf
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

private const val SETTLED_MILLIS = 2_000L

/** What TalkBack is told in the account windows, as a sheet on a phone and as a dialog; what it speaks, only a device shows. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AccountWindowsScreenReaderTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val setAsideList = SyncNotice.GradesSetAside(
        id = 1,
        subject = previewRowKey(SyncCollectionType.Rubrics, "r"),
        device = null,
        rubricName = "Oral exam",
        grades = persistentListOf(setAsideGrade()),
        isSeen = false,
    )

    private fun syncChangesViewModel(notices: FakeSyncNotices) = SyncChangesViewModel(
        SyncChangesUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), notices, FakeSyncService()),
    )

    private fun onPhoneAndDesktop(test: ComposeUiTest.() -> Unit) = listOf(400 to 800, 1_200 to 900).forEach { (width, height) ->
        runDesktopComposeUiTest(width = width, height = height, block = test)
    }

    private fun ComposeUiTest.show(window: @Composable () -> Unit) {
        setContent { CompositionLocalProvider(LocalIsScreenReaderOn provides true) { AppTheme { window() } } }
        settle()
    }

    private fun ComposeUiTest.settle() {
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        waitForIdle()
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        settle()
    }

    private fun ComposeUiTest.assertAnnounced(error: String) {
        val isLive = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        onNode(isLive, useUnmergedTree = true).assertExists()
        onNode(isLive and hasText(error), useUnmergedTree = true).assertExists()
    }

    private fun ComposeUiTest.showDeletion(deletion: DeletionFakes, service: FakeAccountService) {
        val viewModel = deleteAccountViewModel(service, deletion)
        show { DeleteAccountWindow(onDismiss = {}, onSignIn = {}, leaveScreens = {}, viewModel = viewModel) }
    }

    @Test
    fun signingIn_everyStepStartsAtItsTitle() = onPhoneAndDesktop {
        val viewModel = signInViewModel(FakeAccountService())
        show { SignInWindow(onDismiss = {}, onDeleteAccount = {}, onMySharedItems = null, viewModel = viewModel) }
        onNodeWithText("Sync your devices").assertIsFocused()

        tap("Continue with email")
        onNode(hasText("Continue with email") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertIsFocused()

        tap("Forgot password?")
        onNodeWithText("Reset your password").assertIsFocused()
    }

    @Test
    fun theTermsForStudentsData_startAtTheirTitle_andSayWhatTheLinkAndTheButtonsAre() = onPhoneAndDesktop {
        val viewModel = firstSyncViewModel(
            FakeSyncSetup().apply { state.value = SyncSetupState.Asks(SyncSetupQuestion.AcceptTerms("uid-1")) },
        )
        show {
            FirstSyncWindow(
                isAllowed = true,
                isAccountWindowOpen = false,
                leaveScreens = {},
                onShowingChange = {},
                viewModel = viewModel,
            )
        }

        onNode(hasText("Students’ data") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertIsFocused()
        listOf("Terms for students’ data", "Accept and synchronise", "Not now").forEach { text ->
            onNode(hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).assertHasClickAction()
        }
    }

    /** Only the sheet: beside a rail the list is a panel, which moves no focus of a screen reader. */
    @Test
    fun syncChanges_theListAndTheSetAsideGradesStartAtTheirTitles() = runDesktopComposeUiTest(width = 400, height = 800) {
        val viewModel = syncChangesViewModel(FakeSyncNotices(setAsideList))
        show { SyncChangesWindow(railWidth = null, onDismiss = {}, onOpenRubric = {}, onOpenClass = {}, viewModel = viewModel) }
        onNodeWithText("What sync changed").assertIsFocused()

        tap("See the grade")

        onNodeWithText("1 grade set aside").assertIsFocused()
    }

    @Test
    fun aRefusedSignIn_isAnnounced() = onPhoneAndDesktop {
        val service = FakeAccountService().apply { signInResult = AccountError.WrongCredentials.left() }
        val viewModel = signInViewModel(service)
        show { SignInWindow(onDismiss = {}, onDeleteAccount = {}, onMySharedItems = null, viewModel = viewModel) }
        tap("Continue with email")
        onAllNodes(hasSetTextAction())[0].performTextInput("who@example.com")
        onAllNodes(hasSetTextAction())[1].performTextInput("secret123")

        tap("Sign in")

        assertAnnounced("Email or password is not correct.")
    }

    @Test
    fun deleting_startsAtTheQuestionAndEndsAtTheAnswer() = onPhoneAndDesktop {
        val service = signedInWith()
        showDeletion(DeletionFakes(service), service)
        onNodeWithText("Delete your account?").assertIsFocused()
        onNode(hasSetTextAction()).performTextInput("secret123")

        tap("Delete account")

        onNodeWithText("Your account was deleted").assertIsFocused()
    }

    @Test
    fun aWrongPasswordForDeleting_isAnnounced() = onPhoneAndDesktop {
        val service = signedInWith()
        val deletion = DeletionFakes(service).apply {
            deleteResult = DeleteAccountProblem.NotStarted(ConfirmSignInError.Failed(AccountError.WrongCredentials)).left()
        }
        showDeletion(deletion, service)
        onNode(hasSetTextAction()).performTextInput("secret123")

        tap("Delete account")

        assertAnnounced("The password is not correct. Nothing has changed.")
    }
}
