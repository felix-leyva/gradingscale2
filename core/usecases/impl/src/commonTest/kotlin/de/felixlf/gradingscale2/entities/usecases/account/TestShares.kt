package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.toImmutableSet

internal fun shareId(number: Int): ShareId = checkNotNull(ShareId.parseOrNull("share".padEnd(21, '-') + number))

/** The box ticked, with these items shown. */
internal fun stopping(vararg numbers: Int): SharesChoice = SharesChoice.Stop(numbers.map(::shareId).toImmutableSet())

/** What is offered for an account; without arguments: known only from the marker. */
internal fun unfinished(
    removes: Boolean = false,
    canCancel: Boolean? = false,
    shares: SharesChoice? = null,
    isSharesOpen: Boolean = true,
) = UnfinishedDeletion.Account(removes, canCancel, shares, isSharesOpen)
