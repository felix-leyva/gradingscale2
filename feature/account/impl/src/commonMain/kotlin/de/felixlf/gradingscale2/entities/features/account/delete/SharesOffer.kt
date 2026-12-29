package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

/**
 * What the window says about shared items; no offer at all means nothing to ask. [shown] is null if they could not be read:
 * then no number is shown, and nothing is removed without asking again.
 */
internal data class SharesOffer(
    val shown: ImmutableSet<ShareId>?,
    val stops: Boolean = true,
) {
    val choice: SharesChoice = if (stops) SharesChoice.Stop(shown ?: persistentSetOf()) else SharesChoice.Keep
}
