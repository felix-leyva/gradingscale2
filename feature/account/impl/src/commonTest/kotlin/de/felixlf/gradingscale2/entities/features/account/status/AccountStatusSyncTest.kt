package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What sync adds to the mark on the gear, the row in the settings and the notice. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountStatusSyncTest {
    private val sync = FakeSyncService(SyncPhase.Synced)
    private val notices = FakeSyncNotices()
    private val account = FakeAccountService(AccountSession.SignedIn(testAccount(email = "ana@example.com"), survivesRestart = true))

    private val rubric = RowKey(SyncCollectionType.Rubrics, persistentListOf("r"))
    private val seen = SyncNotice.GradesSetAside(3, rubric, null, "Oral exam", persistentListOf(), isSeen = true)
    private val refused = SyncNotice.NotAccepted(rubric, "Presentation", null, isDeletion = false, code = "X")

    private fun TestScope.model(): AccountStatusUIModelImpl {
        val sut = AccountStatusUIModelImpl(backgroundScope, account, FakeAccountDeletionDao(), FakeLocalDataDao(), sync, notices)
        backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        return sut
    }

    private fun TestScope.shown(sut: AccountStatusUIModelImpl, phase: SyncPhase, waiting: Int = 0): AccountStatusUIState {
        sync.status.value = SyncStatus(phase, waiting)
        runCurrent()
        return sut.uiState.value
    }

    private fun signedIn(mark: SyncMark, waiting: Int = 0) = AccountStatusUIState.SignedIn(mark, waiting)

    @Test
    fun `the current sync state is shown before anyone collects`() = runTest {
        sync.status.value = SyncStatus(SyncPhase.Paused(SyncPause.APP_TOO_OLD), waitingChanges = 4)
        val sut = AccountStatusUIModelImpl(backgroundScope, account, FakeAccountDeletionDao(), FakeLocalDataDao(), sync, notices)

        assertEquals(signedIn(SyncMark.UpdateNeeded, waiting = 4), sut.uiState.value)
    }

    @Test
    fun `synced is not said before the notices were read`() = runTest {
        val sut = AccountStatusUIModelImpl(backgroundScope, account, FakeAccountDeletionDao(), FakeLocalDataDao(), sync, notices)

        assertEquals(signedIn(SyncMark.None), sut.uiState.value)
    }

    @Test
    fun `the notice has a card for exactly the pauses which hide the first sync`() = runTest {
        val sut = model()

        SyncPause.entries.forEach { reason ->
            val state = shown(sut, SyncPhase.Paused(reason))
            val hasCard = state is AccountStatusUIState.Expired || state is AccountStatusUIState.DeletionOpen ||
                state is AccountStatusUIState.SignedIn && state.mark == SyncMark.UpdateNeeded
            assertEquals(PauseCard.of(SyncPhase.Paused(reason)) != null, hasCard, "$reason")
        }
    }

    @Test
    fun `the mark follows the phase and carries the waiting changes`() = runTest {
        val sut = model()

        assertEquals(signedIn(SyncMark.Synced), sut.uiState.value)
        assertEquals(signedIn(SyncMark.Syncing, waiting = 1), shown(sut, SyncPhase.Syncing, waiting = 1))
        assertEquals(signedIn(SyncMark.Offline, waiting = 7), shown(sut, SyncPhase.Offline, waiting = 7))
    }

    @Test
    fun `only changes which were not seen or were refused are something to look at`() = runTest {
        val sut = model()

        notices.notices.value = listOf<SyncNotice>(seen).toImmutableList()
        runCurrent()
        assertEquals(signedIn(SyncMark.Synced), sut.uiState.value)

        notices.notices.value = listOf(seen, refused).toImmutableList()
        runCurrent()
        assertEquals(signedIn(SyncMark.ToLookAt), sut.uiState.value)
    }

    @Test
    fun `an account which the server no longer has is a deletion which is not finished`() = runTest {
        val sut = model()

        assertEquals(
            AccountStatusUIState.DeletionOpen(DeletionNotice.AccountNotDeleted),
            shown(sut, SyncPhase.Paused(SyncPause.ACCOUNT_DELETED)),
        )
    }

    @Test
    fun `an expired sign-in found by sync is told before the session knows it, with the waiting changes`() = runTest {
        val sut = model()

        assertEquals(AccountStatusUIState.Expired(2), shown(sut, SyncPhase.Paused(SyncPause.SIGN_IN_EXPIRED), waiting = 2))
        account.session.value = AccountSession.SignInExpired(testAccount(email = "ana@example.com"))
        runCurrent()
        assertEquals(AccountStatusUIState.Expired(2), sut.uiState.value)
    }

    @Test
    fun `the notices are not read while sync is off`() = runTest {
        sync.status.value = SyncStatus(SyncPhase.Off, waitingChanges = 0)
        val sut = model()

        assertEquals(signedIn(SyncMark.None), sut.uiState.value)
        assertEquals(0, notices.observers)
    }
}
