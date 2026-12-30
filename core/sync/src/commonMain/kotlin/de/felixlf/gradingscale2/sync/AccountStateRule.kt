package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/**
 * Is it still the same state of the account, and is this device still the one that the account knows (§15)? Pure, over the last
 * epoch that this device knows, also while it downloads everything. For a database without a batch in flight.
 *
 * | Known here | Server | Decision |
 * |---|---|---|
 * | any | an ack ahead of this database | old copy |
 * | none, a complete download has begun | none | nothing to download |
 * | none | any | go on |
 * | E | E | go on |
 * | E | higher | download everything again |
 * | E | lower or none | stop |
 */
internal object AccountStateRule {
    /** For the last two lines the caller asks for a deletion first: a deleted account has no epoch either. */
    fun decide(known: SyncState, server: ServerMeta): AccountStateDecision {
        val ack = server.ack
        val epoch = server.epoch
        return when {
            ack != null && AckVerdict.isOldCopy(ack, known.nextSeq) -> AccountStateDecision.OldCopy(ack)
            known.knowsNoEpoch && known.resync != null && epoch == null -> AccountStateDecision.NothingToDownload
            known.knowsNoEpoch || known.isOfEpoch(epoch) -> AccountStateDecision.GoOn
            epoch != null && known.isBehind(epoch) -> AccountStateDecision.DownloadAgain(epoch)
            else -> AccountStateDecision.Stop
        }
    }
}
