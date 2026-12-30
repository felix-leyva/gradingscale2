package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncState

/**
 * Is it still the same state of the account (§15)? Pure, over the last epoch that this device knows, also while it downloads
 * everything.
 *
 * | Known here | Server | Decision |
 * |---|---|---|
 * | none | any | go on |
 * | E | E | go on |
 * | E | higher | download everything again |
 * | E | lower or none | stop |
 */
internal object AccountStateRule {
    /** For the last two lines the caller asks for a deletion first: a deleted account has no epoch either. */
    fun decide(known: SyncState, serverEpoch: Long?): AccountStateDecision = when {
        known.knowsNoEpoch || known.isOfEpoch(serverEpoch) -> AccountStateDecision.GoOn
        serverEpoch != null && known.isBehind(serverEpoch) -> AccountStateDecision.DownloadAgain(serverEpoch)
        else -> AccountStateDecision.Stop
    }
}
