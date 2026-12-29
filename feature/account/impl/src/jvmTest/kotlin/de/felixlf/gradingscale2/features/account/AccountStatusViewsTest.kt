package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModelImpl
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.features.account.status.AccountButton
import de.felixlf.gradingscale2.features.account.status.AccountRailButton
import de.felixlf.gradingscale2.features.account.status.AccountStatusViewModel
import de.felixlf.gradingscale2.features.account.status.StatusNotice
import de.felixlf.gradingscale2.theme.AppTheme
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

/** The button, the rail item and the notice as they follow the session. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AccountStatusViewsTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val deletions = FakeAccountDeletionDao()
    private val sync = FakeSyncService(SyncPhase.Off)

    private fun ComposeUiTest.show(
        session: AccountSession,
        content: @Composable (AccountStatusViewModel) -> Unit,
    ): FakeAccountService {
        val accountService = FakeAccountService(session)
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val viewModel = AccountStatusViewModel(
            AccountStatusUIModelImpl(scope, accountService, deletions, FakeLocalDataDao(), sync, FakeSyncNotices()),
        )
        setContent { AppTheme { content(viewModel) } }
        waitForIdle()
        return accountService
    }

    private val expired = AccountSession.SignInExpired(testAccount())

    @Test
    fun button_saysSignIn_onlyWhenSignedOut() = runComposeUiTest {
        val accountService = show(AccountSession.Restoring) { AccountButton(Modifier, onClick = {}, viewModel = it) }

        onNodeWithContentDescription("Account").assertHasClickAction()
        onNodeWithContentDescription("Sign in").assertDoesNotExist()
        accountService.session.value = AccountSession.SignedOut
        waitForIdle()
        onNodeWithContentDescription("Sign in").assertHasClickAction()
    }

    @Test
    fun button_saysInWords_thatTheSignInExpired() = runComposeUiTest {
        show(expired) { AccountButton(Modifier, onClick = {}, viewModel = it) }

        onNodeWithContentDescription("Account, sign-in expired").assertHasClickAction()
        onNodeWithText("T").assertExists()
    }

    @Test
    fun railItem_withoutLabel_keepsTheWordsForScreenReaders() = runComposeUiTest {
        var clicks = 0
        show(AccountSession.SignedOut) {
            AccountRailButton(Modifier, showLabel = false, onClick = { clicks++ }, viewModel = it)
        }

        onNodeWithText("Sign in").assertDoesNotExist()
        onNodeWithContentDescription("Sign in").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun railItem_showsTheLabel() = runComposeUiTest {
        show(AccountSession.SignedOut) { AccountRailButton(Modifier, showLabel = true, onClick = {}, viewModel = it) }

        onNodeWithContentDescription("Sign in").assertHasClickAction()
    }

    @Test
    fun notice_appearsOnlyForAnExpiredSignIn() = runComposeUiTest {
        var signInTaps = 0
        val accountService = show(AccountSession.SignedIn(testAccount(), survivesRestart = true)) {
            StatusNotice(Modifier, onSignInAgain = { signInTaps++ }, onFinishDeletion = {}, onUpdate = null, viewModel = it)
        }
        onNodeWithText("Sync is paused").assertDoesNotExist()

        accountService.session.value = expired
        waitForIdle()

        onNodeWithText("Sync is paused").assertExists()
        onNodeWithText("Sign in again").performClick()
        assertEquals(1, signInTaps)
    }

    @Test
    fun anUnfinishedDeletion_comesBeforeTheExpiredSignIn_andIsInTheNameOfTheButton() = runComposeUiTest {
        deletions.record.value = PendingAccountDeletion("uid-1", removesLocalData = false, stage = AccountDeletionStage.Account)
        var finishTaps = 0
        show(expired) {
            Column {
                AccountButton(Modifier, onClick = {}, viewModel = it)
                StatusNotice(Modifier, onSignInAgain = {}, onFinishDeletion = { finishTaps++ }, onUpdate = null, viewModel = it)
            }
        }

        onNodeWithContentDescription("Account, deletion not finished").assertHasClickAction()
        onNodeWithText("Sync is paused").assertDoesNotExist()
        onNodeWithText("Your account is not deleted yet").assertExists()
        onNodeWithText("Finish deleting").performClick()
        assertEquals(1, finishTaps)
    }

    @Test
    fun button_andRailItem_sayTheSyncState() = runComposeUiTest {
        show(AccountSession.SignedIn(testAccount(), survivesRestart = true)) {
            Column {
                AccountButton(Modifier, onClick = {}, viewModel = it)
                AccountRailButton(Modifier, showLabel = true, onClick = {}, viewModel = it)
            }
        }
        onAllNodesWithContentDescription("Account").assertCountEquals(2)

        sync.status.value = SyncStatus(SyncPhase.Offline, waitingChanges = 2)
        waitForIdle()

        onAllNodesWithContentDescription("Account, offline").assertCountEquals(2)
    }

    @Test
    fun notice_asksToUpdate_namesTheWaitingChanges_andHasNoButtonWithoutAWayToUpdate() = runComposeUiTest {
        sync.status.value = SyncStatus(SyncPhase.Paused(SyncPause.APP_TOO_OLD), waitingChanges = 4)
        var onUpdate by mutableStateOf<(() -> Unit)?>(null)
        var updateTaps = 0
        show(AccountSession.SignedIn(testAccount(), survivesRestart = true)) {
            StatusNotice(Modifier, onSignInAgain = {}, onFinishDeletion = {}, onUpdate = onUpdate, viewModel = it)
        }
        onNodeWithText("Update the app to keep syncing").assertExists()
        onNodeWithText("4 changes", substring = true).assertExists()
        onNodeWithText("Update").assertDoesNotExist()

        onUpdate = { updateTaps++ }
        waitForIdle()
        onNodeWithText("Update").performClick()

        assertEquals(1, updateTaps)
    }
}
