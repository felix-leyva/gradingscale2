package de.felixlf.gradingscale2.entities.features.account.announcement

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_sync_signed_in_snackbar
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach

/**
 * The snackbar after a sign-in (v1 05), once the setup is done and everything is synced. One instance, so that it outlives
 * the screens and remembers what was said: several account buttons would each say it. A sign-in which was there when the
 * app started is not announced.
 */
internal class SignInAnnouncement(
    private val accountService: AccountService,
    private val syncSetup: SyncSetup,
    private val getSyncWord: GetSyncWordUseCase,
    private val showSnackbar: ShowSnackbarUseCase,
) : SignInAnnouncementEntry {
    private var wasSignedOut = false
    private var isDue = false

    override suspend fun invoke() {
        combine(accountService.session.onEach(::note), syncSetup.state, getSyncWord()) { _, setup, word ->
            setup == SyncSetupState.Done && word == SyncWord.Synced
        }.collect { isInSync -> if (isInSync && isDue) announce() }
    }

    private fun note(session: AccountSession) {
        when (session) {
            AccountSession.Restoring -> Unit
            AccountSession.SignedOut, is AccountSession.SignInExpired -> {
                wasSignedOut = true
                isDue = false
            }
            is AccountSession.SignedIn -> if (wasSignedOut) {
                wasSignedOut = false
                isDue = true
            }
        }
    }

    private suspend fun announce() {
        isDue = false
        showSnackbar(
            message = Res.string.account_sync_signed_in_snackbar,
            actionLabel = null,
            duration = ShowSnackbarUseCase.SnackbarDuration.Short,
        )
    }
}
