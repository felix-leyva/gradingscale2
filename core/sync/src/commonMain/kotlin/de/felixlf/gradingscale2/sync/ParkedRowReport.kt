package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.ParkReason

/**
 * For diagnostics (§7.2): a server row could not be taken over, or not completely. Called after the commit, and once for each
 * reason of a row, not with every pull; never for [ParkReason.IN_USE], which is no fault. It takes no key and no text, because
 * rows hold pupil names; [ParkReason] and the `wireName` of the collection, or `unknown`, are all it gets.
 */
fun interface ParkedRowReport {
    operator fun invoke(collection: String, reason: ParkReason)
}
