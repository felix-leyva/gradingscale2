package de.felixlf.gradingscale2.entities.features.account.panel

import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AccountPanelUIModelTest {
    private fun record(uid: String) = PendingAccountDeletion(uid, removesLocalData = false, stage = AccountDeletionStage.Online)

    @Test
    fun `AC2_1 where the sign-in window belongs it is asked for, once, and nothing shows`() = runTest {
        listOf(
            AccountSession.Restoring,
            AccountSession.SignedOut,
            AccountSession.SignedIn(testAccount(isEmailConfirmed = false), survivesRestart = true),
        ).forEach { session ->
            val run = PanelTestRun(this, session)

            val sut = run.open()
            runCurrent()

            assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenSignIn), sut.sentEvents(), "$session")
            assertNull(sut.uiState.value.account)
            assertEquals(emptyList(), run.service.calls)
        }
    }

    @Test
    fun `AC2_1 an unfinished deletion of this account goes to the sign-in window, that of another one does not`() = runTest {
        val own = PanelTestRun(this).apply { record.record.value = record("uid-1") }
        val other = PanelTestRun(this).apply { record.record.value = record("uid-2") }

        val ownModel = own.open()
        val otherModel = other.open()
        runCurrent()

        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenSignIn), ownModel.sentEvents())
        assertNull(ownModel.uiState.value.account)
        assertEquals(emptyList(), otherModel.sentEvents())
        assertNotNull(otherModel.uiState.value.account)
        assertEquals(PanelStateCard.Synced(null), otherModel.uiState.value.card)
    }

    @Test
    fun `it shows the account before the server answers anything`() = runTest {
        val run = PanelTestRun(this).apply {
            service.gate = CompletableDeferred()
            deletion.sharesGate = CompletableDeferred()
            deletion.checkGate = CompletableDeferred()
        }

        val sut = run.open()
        runCurrent()

        val state = sut.uiState.value
        assertEquals(PanelAccount("T", "teacher@example.com", AccountProvider.Password, isExpired = false), state.account)
        assertNull(state.sharedCount)
        assertEquals(persistentListOf(), state.signInMethods)
        assertTrue(state.canDeleteAccount)
        assertEquals(1, state.devices.size)
    }

    @Test
    fun `the shared count and the ways to sign in appear when they arrive`() = runTest {
        val run = PanelTestRun(this).apply {
            deletion.shared = DeletionFakes.sharedItems(2)
            deletion.sharesGate = CompletableDeferred()
        }
        val sut = run.open()
        runCurrent()
        assertNull(sut.uiState.value.sharedCount)

        run.deletion.sharesGate?.complete(Unit)
        runCurrent()

        assertEquals(2, sut.uiState.value.sharedCount)
        assertEquals(persistentListOf(AccountProvider.Password), sut.uiState.value.signInMethods)
    }

    @Test
    fun `a list of shares which fails or never comes leaves the row without a number`() = runTest {
        val failed = PanelTestRun(this).apply { deletion.shared = SharingError.Unreachable.left() }
        val silent = PanelTestRun(this).apply { deletion.sharesGate = CompletableDeferred() }

        val failedModel = failed.open()
        val silentModel = silent.open()
        advanceTimeBy(30.seconds)

        assertNull(failedModel.uiState.value.sharedCount)
        assertNull(silentModel.uiState.value.sharedCount)
    }

    @Test
    fun `AC2_7 a deletion found in the background shows its card and takes the delete link away`() = runTest {
        val run = PanelTestRun(this).apply {
            deletion.unfinished = unfinishedAccount()
            deletion.checkGate = CompletableDeferred()
        }
        val sut = run.open()
        runCurrent()
        assertTrue(sut.uiState.value.canSyncNow)

        run.deletion.checkGate?.complete(Unit)
        runCurrent()

        assertEquals(PanelStateCard.DeletionOpen, sut.uiState.value.card)
        assertFalse(sut.uiState.value.canDeleteAccount)
        assertFalse(sut.uiState.value.canSyncNow)
        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `AC2_8 an expired sign-in shows its card without the server, the delete link or sync`() = runTest {
        val run = PanelTestRun(this, AccountSession.SignInExpired(testAccount()))

        val sut = run.open()
        runCurrent()

        val state = sut.uiState.value
        assertEquals(PanelStateCard.Expired(waitingChanges = 0), state.card)
        assertTrue(state.isExpired)
        assertFalse(state.canDeleteAccount)
        assertFalse(state.canSyncNow)
        assertEquals(emptyList(), run.service.calls)
    }

    @Test
    fun `without a server for it deleting is not offered`() = runTest {
        val sut = PanelTestRun(this).apply { canDeleteAccount = false }.open()
        runCurrent()

        assertFalse(sut.uiState.value.canDeleteAccount)
    }

    @Test
    fun `signing out elsewhere closes the panel once, an expiry keeps it`() = runTest {
        val run = PanelTestRun(this)
        val sut = run.open()
        runCurrent()

        run.service.session.value = AccountSession.SignInExpired(testAccount())
        runCurrent()
        assertEquals(emptyList(), sut.sentEvents())
        assertTrue(sut.uiState.value.isExpired)

        run.service.session.value = AccountSession.SignedOut
        runCurrent()
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.Finished), sut.sentEvents())
    }

    @Test
    fun `the look card takes the place of synced`() = runTest {
        val run = PanelTestRun(this)
        val sut = run.open()
        runCurrent()

        run.notices.notices.value = persistentListOf(
            SyncNotice.ClassIsBack(1, rowKey, device = null, className = "9b", evaluationName = "Oral", wasDeletedHere = false),
        )
        runCurrent()

        assertNull(sut.uiState.value.card)
        assertEquals(PanelLookCard(count = 1, saysSynced = true, isAboutOtherDevice = true), sut.uiState.value.look)
        assertFalse(sut.uiState.value.hasSeenChangesOnly)
    }

    @Test
    fun `AC2_6 signing out asks first, and staying signed in takes the question back`() = runTest {
        val run = PanelTestRun(this)
        val sut = run.open()
        runCurrent()

        sut.sendCommand(AccountPanelCommand.SignOut)
        assertEquals(emptyList(), run.signOuts)

        sut.sendCommand(AccountPanelCommand.AskSignOut)
        runCurrent()
        assertEquals(PanelSignOut(), sut.uiState.value.signOut)

        sut.sendCommand(AccountPanelCommand.StaySignedIn)
        runCurrent()
        assertNull(sut.uiState.value.signOut)
        assertEquals(emptyList(), run.signOuts)
    }

    @Test
    fun `AC2_6 signing out keeps the data, runs once and closes after the whole call`() = runTest {
        val run = PanelTestRun(this).apply { signOutGate = CompletableDeferred() }
        val sut = run.open()
        runCurrent()
        sut.sendCommand(AccountPanelCommand.AskSignOut)

        sut.sendCommand(AccountPanelCommand.SignOut)
        sut.sendCommand(AccountPanelCommand.SignOut)
        sut.sendCommand(AccountPanelCommand.StaySignedIn)
        runCurrent()
        assertTrue(sut.uiState.value.isBusy)
        assertEquals(emptyList(), sut.sentEvents())

        run.signOutGate?.complete(Unit)
        runCurrent()

        assertEquals(listOf<SignOutData>(SignOutData.Keep), run.signOuts)
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.Finished), sut.sentEvents())
    }

    @Test
    fun `AC2_6 a sign-out which did not work stays, says so and can be tried again`() = runTest {
        val run = PanelTestRun(this).apply { signOutResult = notSignedOut.left() }
        val sut = run.open()
        runCurrent()
        sut.sendCommand(AccountPanelCommand.AskSignOut)

        sut.sendCommand(AccountPanelCommand.SignOut)
        runCurrent()
        assertEquals(PanelSignOut(hasFailed = true), sut.uiState.value.signOut)
        assertEquals(emptyList(), sut.sentEvents())

        sut.sendCommand(AccountPanelCommand.SignOut)
        runCurrent()
        assertEquals(2, run.signOuts.size)
    }
}
