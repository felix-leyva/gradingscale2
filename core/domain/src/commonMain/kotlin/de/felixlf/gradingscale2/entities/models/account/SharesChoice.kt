package de.felixlf.gradingscale2.entities.models.account

import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.ImmutableSet

/** What becomes of the shared items of an account that is deleted. */
sealed interface SharesChoice {
    /** They stay online for good. */
    data object Keep : SharesChoice

    /**
     * Stop sharing them. [shown] are the items the teacher was told of: consent to two is none to a third, so anything else is
     * asked about first.
     */
    data class Stop(val shown: ImmutableSet<ShareId>) : SharesChoice
}
