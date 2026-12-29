package de.felixlf.gradingscale2.entities.features.account.announcement

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_sync_signed_in_snackbar
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncSetup
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SignInAnnouncementTest {
    private val signedIn = AccountSession.SignedIn(testAccount(), survivesRestart = true)
    private val account = FakeAccountService(AccountSession.Restoring)
    private val setup = FakeSyncSetup()
    private val word = MutableStateFlow<SyncWord>(SyncWord.Unsaid)
    private val said = mutableListOf<StringResource>()

    private fun TestScope.run() {
        val sut = SignInAnnouncement(account, setup, { word }) { message, _, _ ->
            said += message
            ShowSnackbarUseCase.SnackbarResult.Dismissed
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sut() }
    }

    private fun inSync() {
        setup.state.value = SyncSetupState.Done
        word.value = SyncWord.Synced
    }

    private fun signOut() {
        account.session.value = AccountSession.SignedOut
        setup.state.value = SyncSetupState.Off
        word.value = SyncWord.Unsaid
    }

    @Test
    fun `said once when the setup is done and everything is synced`() = runTest {
        run()
        signOut()
        account.session.value = signedIn
        setup.state.value = SyncSetupState.Looking
        word.value = SyncWord.Synced
        assertEquals(emptyList(), said, "the setup is not done")
        word.value = SyncWord.Unsaid
        setup.state.value = SyncSetupState.Done
        assertEquals(emptyList(), said, "not everything is synced")

        inSync()
        word.value = SyncWord.OnlyHere(waitingChanges = 1)
        inSync()

        assertEquals(listOf(Res.string.account_sync_signed_in_snackbar), said)
    }

    @Test
    fun `a sign-in from before the start of the app is not announced`() = runTest {
        run()
        account.session.value = signedIn
        inSync()

        assertEquals(emptyList(), said)
    }

    @Test
    fun `said again after a sign-out and a new sign-in`() = runTest {
        run()
        repeat(2) {
            signOut()
            account.session.value = signedIn
            inSync()
        }

        assertEquals(2, said.size)
    }

    @Test
    fun `signing in again after the sign-in expired is announced`() = runTest {
        account.session.value = AccountSession.SignInExpired(testAccount())
        run()

        account.session.value = signedIn
        inSync()

        assertEquals(1, said.size)
    }

    @Test
    fun `a sign-out before everything was synced forgets the announcement`() = runTest {
        run()
        signOut()
        account.session.value = signedIn
        signOut()

        inSync()

        assertEquals(emptyList(), said)
    }
}
