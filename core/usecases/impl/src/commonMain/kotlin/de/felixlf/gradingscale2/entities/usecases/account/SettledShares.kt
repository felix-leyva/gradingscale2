package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SharesChoice

/**
 * The choice about shared items once the online part is done and it cannot change any more, else null. A record at `Local` is
 * not settled: going on from it, with a new proof, starts the deletion again.
 */
internal val PendingAccountDeletion.settledShares: SharesChoice?
    get() = shares.takeIf { stage == AccountDeletionStage.Account || stage == AccountDeletionStage.AccountRequested }
