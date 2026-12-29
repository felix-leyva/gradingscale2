package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.SyncAck

/** What a round does about the epoch of the account. */
internal sealed interface AccountStateDecision {
    /** A known account, a new one, or a first download. A complete download that has begun goes on where it stopped. */
    data object GoOn : AccountStateDecision

    /** The account was restored to an earlier state: everything has to be downloaded again. */
    data class DownloadAgain(val epoch: Long) : AccountStateDecision

    /** Another copy of this database sends under the same device id ([AckVerdict]). Goes before everything else. */
    data class OldCopy(val ack: SyncAck) : AccountStateDecision

    /** An old copy of a device that never synced, and an account without rows: no page would ever end the download. */
    data object NothingToDownload : AccountStateDecision

    /** The data is gone, or was begun again: nobody can say what the rows here mean for the account. Only an admin can end it. */
    data object Stop : AccountStateDecision
}
