package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Sync found the sign-in expired; the session still counts as signed in. */
class SignInUIModelSyncExpiredTest {
    private val expiredForSync = SyncPhase.Paused(SyncPause.SIGN_IN_EXPIRED)

    private fun signedIn(provider: AccountProvider = AccountProvider.Password) =
        FakeAccountService(AccountSession.SignedIn(testAccount(provider = provider), survivesRestart = true))

    @Test
    fun `it offers the way to sign in again, not the signed-in step`() = runTest {
        val password = signInModel(signedIn(), sync = FakeSyncService(expiredForSync))
        val google = signInModel(signedIn(AccountProvider.Google), sync = FakeSyncService(expiredForSync))

        assertEquals(SignInStep.EmailSignIn, password.uiState.value.step)
        assertEquals("teacher@example.com", password.uiState.value.email)
        assertEquals(SignInStep.Providers, google.uiState.value.step)
    }

    @Test
    fun `any other pause leaves a signed-in teacher signed in`() = runTest {
        val sut = signInModel(signedIn(), sync = FakeSyncService(SyncPhase.Paused(SyncPause.WRITING_PAUSED)))

        assertEquals(SignInStep.SignedIn, sut.uiState.value.step)
    }

    @Test
    fun `signing in again asks for a round, which the unchanged session would not`() = runTest {
        val sync = FakeSyncService(expiredForSync)
        val sut = signInModel(signedIn(), sync = sync)
        assertEquals(0, sync.requestedRounds)

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(1, sut.finishedEvents())
        assertEquals(1, sync.requestedRounds)
    }
}
