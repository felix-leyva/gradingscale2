package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.ImmutableSet

// What the window shows after the use case stopped at the shared items. It is past the marker then, so nothing can be cancelled.

/** The box gets the new number, ticked, and the button has to be tapped again. */
internal fun DeleteAccountUIState.askingAboutShares(items: ImmutableSet<ShareId>): DeleteAccountUIState = copy(
    step = step.pastTheMarker(),
    shares = SharesOffer(shown = items),
    // A settled choice would win over the box. It can be another account's, which came under the open window.
    settledShares = null,
    message = DeletionMessage.SharesChanged,
)

/** The online part is done with [settled]: no box, and that choice is what is sent from now on. */
internal fun DeleteAccountUIState.withSettledShares(settled: SharesChoice): DeleteAccountUIState =
    copy(shares = null, settledShares = settled)

internal fun DeleteAccountStep.pastTheMarker(): DeleteAccountStep.Finish = DeleteAccountStep.Finish(
    canCancel = false,
    asksForProof = (this as? DeleteAccountStep.Finish)?.asksForProof ?: false,
)
