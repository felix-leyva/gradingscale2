package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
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
import de.felixlf.gradingscale2.features.account.status.AccountSettingsRow
import de.felixlf.gradingscale2.features.account.status.AccountStatusMark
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

/** The mark on the gear, the row in the settings and the notice as they follow the session. */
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

    private val signedIn = AccountSession.SignedIn(testAccount(), survivesRestart = true)
    private val deletion = PendingAccountDeletion("uid-1", removesLocalData = false, stage = AccountDeletionStage.Account)

    /** With "Account and sync" the row says exactly [state], or no more than that. */
    private fun ComposeUiTest.assertRow(state: String?) {
        waitForIdle()
        onNode(hasClickAction()).assertTextEquals(*listOfNotNull("Account and sync", state).toTypedArray())
    }

    @Test
    fun row_doesNotSayNotSignedIn_beforeTheSessionIsKnown() = runComposeUiTest {
        val accountService = show(AccountSession.Restoring) { AccountSettingsRow(onClick = {}, viewModel = it) }
        assertRow(null)

        accountService.session.value = AccountSession.SignedOut

        assertRow("Not signed in")
    }

    @Test
    fun row_saysTheStateInWords_andADeletionBeforeAnExpiredSignIn() = runComposeUiTest {
        val accountService = show(signedIn) { AccountSettingsRow(onClick = {}, viewModel = it) }
        assertRow(null)

        listOf(
            SyncPhase.Synced to "Synced",
            SyncPhase.Offline to "Offline",
            SyncPhase.Paused(SyncPause.APP_TOO_OLD) to "Update the app",
        ).forEach { (phase, words) ->
            sync.status.value = SyncStatus(phase, waitingChanges = 0)
            assertRow(words)
        }
        accountService.session.value = expired
        assertRow("Sign-in expired")
        deletions.record.value = deletion
        assertRow("Deletion not finished")
    }

    @Test
    fun row_answersATapOnce() = runComposeUiTest {
        var taps = 0
        show(AccountSession.SignedOut) { AccountSettingsRow(onClick = { taps++ }, viewModel = it) }

        onNodeWithText("Account and sync").performClick()

        assertEquals(1, taps)
    }

    @Test
    fun mark_isSilentWhileNothingWaitsForTheTeacher() = runComposeUiTest {
        val accountService = show(AccountSession.Restoring) { AccountStatusMark(viewModel = it) }
        val mark = SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)
        onNode(mark).assertDoesNotExist()

        accountService.session.value = AccountSession.SignedOut
        waitForIdle()
        onNode(mark).assertDoesNotExist()
        accountService.session.value = signedIn
        listOf(SyncPhase.Synced, SyncPhase.Offline).forEach { phase ->
            sync.status.value = SyncStatus(phase, waitingChanges = 1)
            waitForIdle()
            onNode(mark).assertDoesNotExist()
        }
    }

    @Test
    fun mark_saysWhatWaits_andADeletionBeforeAnExpiredSignIn() = runComposeUiTest {
        show(expired) { AccountStatusMark(viewModel = it) }
        onNode(hasStateDescription("Account, sign-in expired")).assertExists()

        deletions.record.value = deletion
        waitForIdle()

        onNode(hasStateDescription("Account, deletion not finished")).assertExists()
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
    fun anUnfinishedDeletion_comesBeforeTheExpiredSignIn_inTheNoticeToo() = runComposeUiTest {
        deletions.record.value = deletion
        var finishTaps = 0
        show(expired) {
            StatusNotice(Modifier, onSignInAgain = {}, onFinishDeletion = { finishTaps++ }, onUpdate = null, viewModel = it)
        }

        onNodeWithText("Sync is paused").assertDoesNotExist()
        onNodeWithText("Your account is not deleted yet").assertExists()
        onNodeWithText("Finish deleting").performClick()
        assertEquals(1, finishTaps)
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
