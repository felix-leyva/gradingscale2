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
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AccountPanelUIModelTest {
    private fun record(uid: String) = PendingAccountDeletion(uid, removesLocalData = false, stage = AccountDeletionStage.Online)

    @Test
    fun `AC2_1 where the sign-in window belongs it is asked for, once, and nothing shows`() = runTest {
        listOf(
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
    fun `opened while the session is restoring, it waits for it and does not send a teacher to sign in`() = runTest {
        val run = PanelTestRun(this, AccountSession.Restoring)
        val sut = run.open()
        runCurrent()
        assertEquals(emptyList(), sut.sentEvents())
        assertNull(sut.uiState.value.account)

        run.service.session.value = signedInTeacher
        runCurrent()

        assertEquals("teacher@example.com", sut.uiState.value.account?.email)
        assertEquals(persistentListOf(AccountProvider.Password), sut.uiState.value.signInMethods)
        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `a restored session which is signed out goes to the sign-in window, and signing out later closes`() = runTest {
        val signedOut = PanelTestRun(this, AccountSession.Restoring)
        val restored = PanelTestRun(this, AccountSession.Restoring)
        val signedOutModel = signedOut.open()
        val restoredModel = restored.open()
        runCurrent()

        signedOut.service.session.value = AccountSession.SignedOut
        restored.service.session.value = signedInTeacher
        runCurrent()
        restored.service.session.value = AccountSession.SignedOut
        runCurrent()

        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenSignIn), signedOutModel.sentEvents())
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.Finished), restoredModel.sentEvents())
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

    /** The device list is as old as the last round, and nobody is told of a new device. */
    @Test
    fun `opening asks for a round, without a spinner and only signed in`() = runTest {
        val run = PanelTestRun(this)
        val sut = run.open()
        val expired = PanelTestRun(this, AccountSession.SignInExpired(testAccount()))
        expired.open()
        runCurrent()

        assertEquals(1, run.sync.requestedRounds)
        assertFalse(sut.uiState.value.isSyncing)
        assertEquals(0, expired.sync.requestedRounds)
    }

    @Test
    fun `what had no answer offline is asked again once, when the server is back`() = runTest {
        val run = PanelTestRun(this).apply {
            sync.status.value = sync.status.value.copy(phase = SyncPhase.Offline)
            deletion.shared = DeletionFakes.sharedItems(2)
        }
        val sut = run.open()
        runCurrent()
        assertEquals(persistentListOf(), sut.uiState.value.signInMethods)

        repeat(2) {
            run.sync.status.value = run.sync.status.value.copy(phase = SyncPhase.Synced)
            runCurrent()
            assertEquals(persistentListOf(AccountProvider.Password), sut.uiState.value.signInMethods)
            assertEquals(2, sut.uiState.value.sharedCount)
            run.sync.status.value = run.sync.status.value.copy(phase = SyncPhase.Offline)
            runCurrent()
        }
        assertEquals(1, run.service.calls.count { it.startsWith("shares") })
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
    fun `data of another account shows none of its devices and changes, until it is this account's`() = runTest {
        val run = PanelTestRun(this, AccountSession.SignedIn(otherTeacher, survivesRestart = true)).apply {
            localData.syncedUid = testAccount().uid
            setup.state.value = SyncSetupState.NotNow(SetupObstacle.TryLater)
            devices.list.value = devicesOfTheOwner
            notices.notices.value = persistentListOf(classIsBack)
        }
        val sut = run.open()
        runCurrent()

        assertEquals(listOf(true), sut.uiState.value.devices.map { it.isOwn })
        assertNull(sut.uiState.value.devices.single().name)
        assertNull(sut.uiState.value.look)
        assertFalse(sut.uiState.value.hasSeenChangesOnly)

        run.localData.syncedUid = otherTeacher.uid
        run.setup.state.value = SyncSetupState.Done
        runCurrent()

        assertEquals(listOf("Pixel 8", "Laptop of A"), sut.uiState.value.devices.map { it.name })
        assertEquals(1, sut.uiState.value.look?.count)
    }

    @Test
    fun `data which nobody owns shows no devices, an expired sign-in without its account those of the owner`() = runTest {
        val unowned = PanelTestRun(this).apply {
            localData.syncedUid = null
            devices.list.value = devicesOfTheOwner
        }
        val lostAccount = PanelTestRun(this, AccountSession.SignInExpired(null)).apply { devices.list.value = devicesOfTheOwner }
        val otherExpired = PanelTestRun(this, AccountSession.SignInExpired(otherTeacher)).apply {
            devices.list.value = devicesOfTheOwner
        }

        val models = listOf(unowned, lostAccount, otherExpired).map { it.open() }
        runCurrent()

        assertEquals(listOf(1, 2, 1), models.map { it.uiState.value.devices.size })
    }

    @Test
    fun `AC2_6 a session which ends during a sign-out which then fails closes the panel`() = runTest {
        val run = PanelTestRun(this).apply {
            signOutGate = CompletableDeferred()
            signOutResult = notSignedOut.left()
        }
        val sut = run.open()
        runCurrent()
        sut.sendCommand(AccountPanelCommand.AskSignOut)
        sut.sendCommand(AccountPanelCommand.SignOut)

        run.service.session.value = AccountSession.SignedOut
        runCurrent()
        assertEquals(emptyList(), sut.sentEvents())
        run.signOutGate?.complete(Unit)
        runCurrent()

        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.Finished), sut.sentEvents())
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
        assertEquals(PanelSignOut(SignOutStep.Choice(canRemove = true)), sut.uiState.value.signOut)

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
        assertEquals(PanelSignOut(SignOutStep.Choice(canRemove = true), hasFailed = true), sut.uiState.value.signOut)
        assertEquals(emptyList(), sut.sentEvents())

        sut.sendCommand(AccountPanelCommand.SignOut)
        runCurrent()
        assertEquals(2, run.signOuts.size)
    }

    /** The red mark on the gear and the row in the settings lead here (AC3.10). */
    @Test
    fun `AC3_10 an unanswered question about a deleted account opens instead of the panel`() = runTest {
        val question = PendingAccountDeletion("uid-1", removesLocalData = false, AccountDeletionStage.Local, isDeletedElsewhere = true)
        listOf(signedInTeacher, AccountSession.SignInExpired(testAccount()), AccountSession.SignedOut).forEach { session ->
            val sut = PanelTestRun(this, session).apply { record.record.value = question }.open()
            runCurrent()
            assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenDeletion), sut.sentEvents(), "$session")
        }
        val other = PanelTestRun(this).apply { record.record.value = question.copy(uid = "earlier") }.open()
        runCurrent()
        assertEquals(emptyList(), other.sentEvents())
        val answered = PanelTestRun(this, AccountSession.SignedOut).apply { record.record.value = question.copy(isDeletedElsewhere = false) }
        val signIn = answered.open()
        runCurrent()
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenSignIn), signIn.sentEvents())
    }
}
