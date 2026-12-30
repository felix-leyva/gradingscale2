package de.felixlf.gradingscale2.entities.features.account.status

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class AccountStatusUIModelTest {
    private val deletions = FakeAccountDeletionDao()
    private val localData = FakeLocalDataDao()

    /** Sync is off here: what it adds is in [AccountStatusSyncTest]. */
    private fun TestScope.model(service: FakeAccountService) = AccountStatusUIModelImpl(
        scope = backgroundScope,
        accountService = service,
        deletionDao = deletions,
        localData = localData,
        syncService = FakeSyncService(SyncPhase.Off),
        syncNotices = FakeSyncNotices(),
    )

    private fun signedIn(email: String?) = AccountSession.SignedIn(testAccount(email = email), survivesRestart = true)

    @Test
    fun `AC-1 restoring is its own state and can end either way`() = runTest {
        listOf(
            signedIn("zoe@example.com") to AccountStatusUIState.SignedIn("Z"),
            AccountSession.SignedOut to AccountStatusUIState.SignedOut,
        ).forEach { (session, expected) ->
            val service = FakeAccountService(AccountSession.Restoring)

            model(service).uiState.test {
                assertEquals(AccountStatusUIState.Restoring, awaitItem())
                service.session.value = session
                assertEquals(expected, awaitItem())
            }
        }
    }

    @Test
    fun `AC-1 the current session is shown before anyone collects`() = runTest {
        val sut = model(FakeAccountService(signedIn("ana@example.com")))

        assertEquals(AccountStatusUIState.SignedIn("A"), sut.uiState.value)
    }

    @Test
    fun `AC-1 an account without an address has no initial`() = runTest {
        assertEquals(AccountStatusUIState.SignedIn(null), model(FakeAccountService(signedIn(null))).uiState.value)
        assertEquals(AccountStatusUIState.SignedIn(null), model(FakeAccountService(signedIn(""))).uiState.value)
    }

    @Test
    fun `AC-4 an expired session is reported with and without an account`() = runTest {
        val known = FakeAccountService(AccountSession.SignInExpired(testAccount(email = "maria@example.com")))
        val unreadable = FakeAccountService(AccountSession.SignInExpired(null))

        assertEquals(AccountStatusUIState.Expired("M"), model(known).uiState.value)
        assertEquals(AccountStatusUIState.Expired(null), model(unreadable).uiState.value)
    }

    private fun TestScope.shownFor(session: AccountSession, pending: PendingAccountDeletion?): AccountStatusUIState {
        deletions.record.value = pending
        val sut = model(FakeAccountService(session))
        backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        return sut.uiState.value
    }

    private fun pending(stage: AccountDeletionStage, uid: String = "uid-1") =
        PendingAccountDeletion(uid, removesLocalData = false, stage = stage)

    @Test
    fun `AC-4 an unfinished deletion is told while its account is signed in or expired`() = runTest {
        val beforeLocal = AccountDeletionStage.entries - AccountDeletionStage.Local
        listOf(signedIn("ana@example.com"), AccountSession.SignInExpired(testAccount(email = "ana@example.com"))).forEach { session ->
            beforeLocal.forEach { stage ->
                val expected = AccountStatusUIState.DeletionOpen("A", DeletionNotice.AccountNotDeleted)
                assertEquals(expected, shownFor(session, pending(stage)), "$stage")
            }
        }
    }

    @Test
    fun `AC-4 signed out only a deletion that may have reached the account is told`() = runTest {
        listOf(AccountDeletionStage.Online, AccountDeletionStage.Account).forEach { stage ->
            assertEquals(AccountStatusUIState.SignedOut, shownFor(AccountSession.SignedOut, pending(stage)), "$stage")
        }
        assertEquals(
            AccountStatusUIState.DeletionOpen(null, DeletionNotice.AccountNotDeleted),
            shownFor(AccountSession.SignedOut, pending(AccountDeletionStage.AccountRequested)),
        )
    }

    @Test
    fun `AC-4 data left behind is told to whoever is there, another account's deletion only then`() = runTest {
        listOf(AccountSession.SignedOut to null, signedIn("ben@example.com") to "B").forEach { (session, initial) ->
            assertEquals(
                AccountStatusUIState.DeletionOpen(initial, DeletionNotice.DataLeft),
                shownFor(session, pending(AccountDeletionStage.Local, uid = "earlier")),
            )
        }
        assertEquals(
            AccountStatusUIState.SignedIn("B"),
            shownFor(signedIn("ben@example.com"), pending(AccountDeletionStage.AccountRequested, uid = "earlier")),
        )
    }

    @Test
    fun `AC3_9 an account deleted elsewhere is gone, whatever is left of its sign-in`() = runTest {
        listOf(
            signedIn("ana@example.com") to "A",
            AccountSession.SignInExpired(testAccount(email = "ana@example.com")) to "A",
            AccountSession.SignedOut to null,
        ).forEach { (session, initial) ->
            assertEquals(
                AccountStatusUIState.DeletionOpen(initial, DeletionNotice.DataLeft),
                shownFor(session, pending(AccountDeletionStage.Local).copy(isDeletedElsewhere = true)),
            )
        }
        assertEquals(
            AccountStatusUIState.DeletionOpen("A", DeletionNotice.AccountNotDeleted),
            shownFor(signedIn("ana@example.com"), pending(AccountDeletionStage.Local)),
        )
    }

    @Test
    fun `AC-4 a record that only repeats the clear-up is no deletion, whoever is there`() = runTest {
        localData.removedFor.value = "earlier"
        listOf(
            AccountSession.SignedOut to AccountStatusUIState.SignedOut,
            signedIn("ben@example.com") to AccountStatusUIState.SignedIn("B"),
            AccountSession.SignInExpired(testAccount(email = "ben@example.com")) to AccountStatusUIState.Expired("B"),
        ).forEach { (session, expected) ->
            assertEquals(expected, shownFor(session, pending(AccountDeletionStage.Local, uid = "earlier")))
        }
    }

    @Test
    fun `AC-4 the notice goes with the removal, though the record stays`() = runTest {
        localData.removedFor.value = "somebody else"
        deletions.record.value = pending(AccountDeletionStage.Local)

        model(FakeAccountService(AccountSession.SignedOut)).uiState.test {
            assertEquals(AccountStatusUIState.SignedOut, awaitItem())
            assertEquals(AccountStatusUIState.DeletionOpen(null, DeletionNotice.DataLeft), awaitItem())
            localData.removedFor.value = "uid-1"
            assertEquals(AccountStatusUIState.SignedOut, awaitItem())
        }
    }
}
