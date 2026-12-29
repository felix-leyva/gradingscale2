package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * The link in the mail opens elsewhere, so nothing tells the app that the address is confirmed now. Asks the account while
 * somebody waits for it; the new session is what the caller follows. For [SyncServiceImpl] and the first sign-in.
 */
internal class EmailConfirmation(
    private val accounts: AccountService,
    private val visibility: AppVisibility,
) {
    /**
     * When the app is visible and with each of [requests]; never returns. A failure is caught here, because a timeout let out
     * would end this coroutine without a trace, and nobody would ask again.
     */
    suspend fun keepAsking(requests: Flow<Unit>) = merge(visibility.isVisible.filter { it }.map { }, requests)
        .conflate()
        .collect { attempt("Reading the account") { accounts.reload() } }
}
