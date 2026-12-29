package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError

/**
 * The shared items of a deletion (#138). It runs after the marker, so the account can publish nothing new, and before the data
 * and the login go, because without the login nobody could remove what is left.
 */
internal class StopSharingStep(private val shares: AccountShares) {
    /** Right: nothing chosen is left. Nothing is removed while there is an item which [choice] does not name. */
    suspend fun run(uid: String, choice: SharesChoice): Either<DeleteAccountProblem, Unit> = either {
        if (choice is SharesChoice.Stop && shares.isConfigured) {
            val found = shares.list(uid).mapLeft(::listProblem).bind()
            ensure(choice.shown.containsAll(found.items)) { DeleteAccountProblem.SharesToConfirm(found.items) }
            ensure(stopAll(uid, found.items).bind()) { DeleteAccountProblem.SharesNotStopped }
            // Nobody sees them, so a failure here never holds up the deletion.
            found.leftovers.forEach { shares.stop(uid, it) }
        }
    }

    /** False if the server keeps one of them. Offline or signed out ends it at once: the others would fail alike. */
    private suspend fun stopAll(uid: String, items: Set<ShareId>): Either<DeleteAccountProblem, Boolean> = either {
        val stopped = items.map { id ->
            shares.stop(uid, id).fold(
                ifLeft = { error ->
                    endingProblem(error)?.let { raise(it) }
                    false
                },
                ifRight = { true },
            )
        }
        stopped.all { it }
    }

    private fun endingProblem(error: SharingError): DeleteAccountProblem? = when (error) {
        SharingError.Unreachable -> DeleteAccountProblem.Unfinished(AccountError.Offline)
        SharingError.SignInNeeded -> DeleteAccountProblem.Unfinished(AccountError.SessionExpired)
        else -> null
    }

    /** A list which cannot be read proves nothing about what is shared, so it must not read as "some items are left". */
    private fun listProblem(error: SharingError): DeleteAccountProblem =
        endingProblem(error) ?: DeleteAccountProblem.Unfinished(AccountError.Unexpected("shares-not-listed"))
}
