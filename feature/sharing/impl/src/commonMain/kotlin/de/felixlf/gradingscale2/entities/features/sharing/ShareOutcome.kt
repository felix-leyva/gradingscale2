package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.SharingError

/** How a publish ended. */
internal sealed interface ShareOutcome {
    /** Nothing was sent: the item changed into something which cannot be shared. */
    data class Blocked(val blocker: ShareBlocker) : ShareOutcome

    /** [share] is what was really sent, with the id of an earlier try if it repeats one. */
    data class Sent(val share: NewShare, val result: Either<SharingError, PublishedShare>) : ShareOutcome
}
