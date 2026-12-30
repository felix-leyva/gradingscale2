package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.features.account.common.UnfinishedDeletionCheck
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private val PATIENCE = 5.seconds

/** What the panel asks the server at each opening. No answer just leaves the line without its value. */
internal class PanelLookups(
    private val accountService: AccountService,
    private val shares: AccountShares,
    private val unfinishedDeletion: UnfinishedDeletionCheck,
) {
    suspend fun sharedCount(uid: String): Int? =
        if (shares.isConfigured) withTimeoutOrNull(PATIENCE) { shares.list(uid).getOrNull()?.items?.size } else null

    suspend fun signInMethods(): ImmutableList<AccountProvider>? = withTimeoutOrNull(PATIENCE) {
        accountService.signInMethods().getOrNull()?.map { it.provider }?.toImmutableList()
    }

    suspend fun isDeletionUnfinished(): Boolean = unfinishedDeletion() is UnfinishedDeletion.Account
}
